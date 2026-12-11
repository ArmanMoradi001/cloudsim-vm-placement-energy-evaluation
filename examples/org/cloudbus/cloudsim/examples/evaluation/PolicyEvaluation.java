package org.cloudbus.cloudsim.examples.evaluation;

/*
 * Task 5 - Evaluation and comparison of the three placement policies.
 * Runs 3 policies x 5 seeds = 15 independent simulations and writes:
 *   results/task5-runs.csv       (one row per run, all metrics)
 *   results/task5-host-cpu.csv   (per-host CPU/memory utilisation per run)
 */

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import org.cloudbus.cloudsim.BestFitVmAllocationPolicy;
import org.cloudbus.cloudsim.Cloudlet;
import org.cloudbus.cloudsim.CloudletSchedulerSpaceShared;
import org.cloudbus.cloudsim.Datacenter;
import org.cloudbus.cloudsim.DatacenterBroker;
import org.cloudbus.cloudsim.DatacenterCharacteristics;
import org.cloudbus.cloudsim.FirstFitVmAllocationPolicy;
import org.cloudbus.cloudsim.Host;
import org.cloudbus.cloudsim.HostDynamicWorkload;
import org.cloudbus.cloudsim.HostStateHistoryEntry;
import org.cloudbus.cloudsim.Log;
import org.cloudbus.cloudsim.Pe;
import org.cloudbus.cloudsim.Storage;
import org.cloudbus.cloudsim.UtilizationModel;
import org.cloudbus.cloudsim.UtilizationModelFull;
import org.cloudbus.cloudsim.Vm;
import org.cloudbus.cloudsim.VmAllocationPolicy;
import org.cloudbus.cloudsim.VmSchedulerSpaceShared;
import org.cloudbus.cloudsim.WorstFitVmAllocationPolicy;
import org.cloudbus.cloudsim.core.CloudSim;
import org.cloudbus.cloudsim.examples.power.Constants;
import org.cloudbus.cloudsim.power.models.PowerModel;
import org.cloudbus.cloudsim.power.models.PowerModelSpecPowerHpProLiantMl110G4Xeon3040;
import org.cloudbus.cloudsim.power.models.PowerModelSpecPowerHpProLiantMl110G5Xeon3075;
import org.cloudbus.cloudsim.provisioners.BwProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.PeProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.RamProvisionerSimple;

public class PolicyEvaluation {

	private static final int[] SEEDS = { 8604, 8605, 8606, 8607, 8608 };
	private static final String[] POLICIES = { "first", "best", "worst" };

	private static final int NUM_HOSTS = 10;
	private static final int NUM_VMS = 20;
	private static final int NUM_CLOUDLETS = 100;

	private static final int SMALL_HOST_COUNT = 5;
	private static final int SMALL_HOST_PES = 8;
	private static final int LARGE_HOST_PES = 16;
	private static final int SMALL_HOST_RAM = 32 * 1024;
	private static final int LARGE_HOST_RAM = 64 * 1024;

	private static final long FILE_SIZE = 300;
	private static final long OUTPUT_SIZE = 300;
	private static final int CLOUDLET_PES = 1;
	private static final int MIN_CLOUDLET_LENGTH = 20000;
	private static final int MAX_CLOUDLET_LENGTH = 60000;

	private static final String CSV = "results/task5-runs.csv";
	private static final String HOST_CSV = "results/task5-host-cpu.csv";

	/** Idle/max power read from the project's own SPECpower model classes. */
	private static final PowerModel POWER_G4 = new PowerModelSpecPowerHpProLiantMl110G4Xeon3040();
	private static final PowerModel POWER_G5 = new PowerModelSpecPowerHpProLiantMl110G5Xeon3075();
	private static final double P_IDLE_G4 = POWER_G4.getPower(0.0);
	private static final double P_MAX_G4 = POWER_G4.getPower(1.0);
	private static final double P_IDLE_G5 = POWER_G5.getPower(0.0);
	private static final double P_MAX_G5 = POWER_G5.getPower(1.0);

	public static void main(String[] args) {
		Log.disable(); // keep the 15-run output readable; results go to CSV/stdout
		createDirectory("results");

		Map<String, List<RunResult>> byPolicy = new HashMap<String, List<RunResult>>();
		for (String policy : POLICIES) {
			byPolicy.put(policy, new ArrayList<RunResult>());
		}

		try {
			PrintWriter csv = new PrintWriter(new FileWriter(CSV));
			PrintWriter hostCsv = new PrintWriter(new FileWriter(HOST_CSV));
			csv.println("Policy,Random Seed,Active Hosts,Average CPU Utilization (%),"
					+ "CPU Std Dev (%),Average Memory Utilization (%),Memory Std Dev (%),"
					+ "Makespan (s),Average Response Time (s),Total Energy (J)");
			hostCsv.println("Policy,Random Seed,Host ID,CPU Utilization (%),Memory Utilization (%),Energy (J)");

			for (String policy : POLICIES) {
				for (int seed : SEEDS) {
					RunResult result = run(policy, seed);
					byPolicy.get(policy).add(result);

					csv.printf(Locale.US,
							"%s,%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f%n",
							policy, seed, result.activeHosts, result.avgCpu, result.stdCpu,
							result.avgMem, result.stdMem, result.makespan,
							result.avgResponse, result.energy);
					for (int h = 0; h < NUM_HOSTS; h++) {
						hostCsv.printf(Locale.US, "%s,%d,%d,%.4f,%.4f,%.4f%n",
								policy, seed, h, result.cpuPerHost[h],
								result.memPerHost[h], result.energyPerHost[h]);
					}
					System.out.printf(Locale.US,
							"%-6s seed=%d  hosts=%d  cpu=%.2f%%  mem=%.2f%%  makespan=%.2fs  "
									+ "resp=%.2fs  energy=%.2fJ  cloudlets=%d/%d%n",
							policy, seed, result.activeHosts, result.avgCpu, result.avgMem,
							result.makespan, result.avgResponse, result.energy,
							result.successful, result.cloudletsReceived);
				}
			}
			csv.close();
			hostCsv.close();

			System.out.println();
			System.out.println("========== MEAN +/- STD DEV ACROSS 5 SEEDS ==========");
			System.out.printf(Locale.US,
					"%-8s %12s %14s %14s %14s %14s %16s%n",
					"Policy", "ActiveHosts", "CPU(%)", "CPU std", "MEM(%)", "MEM std", "Energy(J)");
			for (String policy : POLICIES) {
				List<RunResult> runs = byPolicy.get(policy);
				System.out.printf(Locale.US,
						"%-8s %12.2f %14.2f %14.2f %14.2f %14.2f %16.2f%n",
						policy, mean(active(runs)), mean(cpu(runs)), std(cpu(runs)),
						mean(mem(runs)), std(mem(runs)), mean(energy(runs)));
				System.out.printf(Locale.US,
						"%-8s %12.2f %14.2f %14.2f %14.2f %14.2f %16.2f  (std)%n",
						"", std(active(runs)), std(cpu(runs)), std(cpu(runs)),
						std(mem(runs)), std(mem(runs)), std(energy(runs)));
			}
			System.out.println("Results written to " + CSV + " and " + HOST_CSV);
			System.out.println("Power constants: G4 idle=" + P_IDLE_G4 + " W, max=" + P_MAX_G4
					+ " W; G5 idle=" + P_IDLE_G5 + " W, max=" + P_MAX_G5 + " W");
		} catch (IOException e) {
			e.printStackTrace();
			System.exit(1);
		}
	}

	private static RunResult run(String policyName, int seed) {
		// CloudSim.init() calls initialize(), which resets entities, event queues and clock.
		CloudSim.init(1, Calendar.getInstance(), false);

		List<HostDynamicWorkload> hosts = createHostList();
		VmAllocationPolicy policy = createPolicy(policyName, hosts);
		Datacenter datacenter = createDatacenter(hosts, policy);

		DatacenterBroker broker = null;
		try {
			broker = new DatacenterBroker("Broker_" + policyName + "_" + seed);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		int brokerId = broker.getId();

		List<Vm> vmlist = createVmList(brokerId);
		List<Cloudlet> cloudletList = createCloudletList(brokerId, new Random(seed));

		broker.submitVmList(vmlist);
		broker.submitCloudletList(cloudletList);
		for (int i = 0; i < NUM_CLOUDLETS; i++) {
			broker.bindCloudletToVm(cloudletList.get(i).getCloudletId(), i % NUM_VMS);
		}

		CloudSim.startSimulation();
		List<Cloudlet> results = broker.getCloudletReceivedList();
		CloudSim.stopSimulation();

		return computeMetrics(policyName, seed, datacenter, policy, hosts, vmlist, results);
	}

	private static List<HostDynamicWorkload> createHostList() {
		List<HostDynamicWorkload> hosts = new ArrayList<HostDynamicWorkload>();
		for (int i = 0; i < NUM_HOSTS; i++) {
			boolean isSmall = i < SMALL_HOST_COUNT;
			int pes = isSmall ? SMALL_HOST_PES : LARGE_HOST_PES;
			int ram = isSmall ? SMALL_HOST_RAM : LARGE_HOST_RAM;
			int mips = isSmall ? Constants.HOST_MIPS[0] : Constants.HOST_MIPS[1];

			List<Pe> peList = new ArrayList<Pe>();
			for (int j = 0; j < pes; j++) {
				peList.add(new Pe(j, new PeProvisionerSimple(mips)));
			}
			hosts.add(new HostDynamicWorkload(
					i,
					new RamProvisionerSimple(ram),
					new BwProvisionerSimple(Constants.HOST_BW),
					Constants.HOST_STORAGE,
					peList,
					new VmSchedulerSpaceShared(peList)));
		}
		return hosts;
	}

	private static VmAllocationPolicy createPolicy(String name, List<? extends Host> hosts) {
		if ("best".equals(name)) {
			return new BestFitVmAllocationPolicy(hosts);
		}
		if ("worst".equals(name)) {
			return new WorstFitVmAllocationPolicy(hosts);
		}
		return new FirstFitVmAllocationPolicy(hosts);
	}

	private static Datacenter createDatacenter(List<? extends Host> hosts, VmAllocationPolicy policy) {
		DatacenterCharacteristics characteristics = new DatacenterCharacteristics(
				"x86", "Linux", "Xen", hosts, 10.0, 3.0, 0.05, 0.001, 0.0);
		try {
			return new Datacenter("Datacenter_" + policy.getClass().getSimpleName(),
					characteristics, policy, new LinkedList<Storage>(), 0);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	private static List<Vm> createVmList(int brokerId) {
		int[] typeIndex = { 2, 0, 1 };
		List<Vm> vmlist = new ArrayList<Vm>();
		for (int i = 0; i < NUM_VMS; i++) {
			int idx = typeIndex[i % typeIndex.length];
			vmlist.add(new Vm(i, brokerId,
					Constants.VM_MIPS[idx], Constants.VM_PES[idx], Constants.VM_RAM[idx],
					Constants.VM_BW, Constants.VM_SIZE, "Xen", new CloudletSchedulerSpaceShared()));
		}
		return vmlist;
	}

	private static List<Cloudlet> createCloudletList(int brokerId, Random random) {
		List<Cloudlet> list = new ArrayList<Cloudlet>();
		UtilizationModel model = new UtilizationModelFull();
		for (int i = 0; i < NUM_CLOUDLETS; i++) {
			long length = MIN_CLOUDLET_LENGTH
					+ random.nextInt(MAX_CLOUDLET_LENGTH - MIN_CLOUDLET_LENGTH + 1);
			Cloudlet cloudlet = new Cloudlet(i, length, CLOUDLET_PES, FILE_SIZE, OUTPUT_SIZE,
					model, model, model);
			cloudlet.setUserId(brokerId);
			list.add(cloudlet);
		}
		return list;
	}

	private static RunResult computeMetrics(String policyName, int seed, Datacenter datacenter,
			VmAllocationPolicy policy, List<HostDynamicWorkload> hosts,
			List<Vm> vmlist, List<Cloudlet> results) {

		Map<String, Host> placement = getPlacement(policy);
		if (placement == null || placement.size() != NUM_VMS) {
			throw new RuntimeException("Policy " + policyName + " placed " +
					(placement == null ? 0 : placement.size()) + " VMs instead of " + NUM_VMS);
		}
		if (datacenter.getHostList().size() != NUM_HOSTS || results.size() != NUM_CLOUDLETS) {
			throw new RuntimeException("Wrong host/cloudlet count in " + policyName + "/" + seed);
		}
		if (!datacenter.getVmAllocationPolicy().getClass().getSimpleName()
				.equals(policy.getClass().getSimpleName())) {
			throw new RuntimeException("Wrong policy active in datacenter");
		}

		RunResult r = new RunResult();
		r.policy = policyName;
		r.seed = seed;
		r.cloudletsReceived = results.size();
		r.successful = 0;

		double earliestSubmission = Double.MAX_VALUE;
		double latestFinish = 0.0;
		double totalResponse = 0.0;
		for (Cloudlet cloudlet : results) {
			if (cloudlet.getCloudletStatus() != Cloudlet.SUCCESS) {
				continue;
			}
			r.successful++;
			double submission = cloudlet.getSubmissionTime();
			double finish = cloudlet.getFinishTime();
			earliestSubmission = Math.min(earliestSubmission, submission);
			latestFinish = Math.max(latestFinish, finish);
			totalResponse += finish - submission;
		}
		r.makespan = latestFinish - earliestSubmission;
		r.avgResponse = r.successful == 0 ? 0 : totalResponse / r.successful;
		if (r.makespan <= 0) {
			throw new RuntimeException("Non-positive makespan");
		}

		int[] vmCount = new int[NUM_HOSTS];
		double[] allocatedRam = new double[NUM_HOSTS];
		double[] allocatedMips = new double[NUM_HOSTS];
		for (Vm vm : vmlist) {
			Host host = placement.get(vm.getUid());
			if (host == null) {
				throw new RuntimeException("VM " + vm.getId() + " has no placement");
			}
			int h = host.getId();
			vmCount[h]++;
			allocatedRam[h] += vm.getRam();
			allocatedMips[h] += vm.getMips();
			if (allocatedRam[h] > host.getRam() || allocatedMips[h] > host.getTotalMips()) {
				throw new RuntimeException("Capacity exceeded on host " + h);
			}
		}

		double[] cpu = new double[NUM_HOSTS];
		double[] mem = new double[NUM_HOSTS];
		double[] energyPerHost = new double[NUM_HOSTS];
		for (int h = 0; h < NUM_HOSTS; h++) {
			HostDynamicWorkload host = hosts.get(h);
			mem[h] = 100.0 * allocatedRam[h] / host.getRam();
			if (vmCount[h] == 0) {
				cpu[h] = 0.0; // inactive host: powered off in this model
				energyPerHost[h] = 0.0;
				continue;
			}
			double[] integrated = integrate(host, r.makespan, idlePower(host), maxPower(host));
			cpu[h] = 100.0 * integrated[0];
			energyPerHost[h] = integrated[1];
			r.energy += integrated[1];
		}
		r.activeHosts = countActive(vmCount);
		r.avgCpu = mean(cpu);
		r.stdCpu = std(cpu);
		r.avgMem = mean(mem);
		r.stdMem = std(mem);
		r.cpuPerHost = cpu;
		r.memPerHost = mem;
		r.energyPerHost = energyPerHost;
		return r;
	}

	/**
	 * Time-weighted integration of allocated MIPS and linear power over
	 * [0, makespan]. The state recorded at time t applies until the next entry;
	 * the final state is held until makespan. Idle power is included for every
	 * active host over the whole period.
	 *
	 * @return [average CPU utilisation as fraction, energy in Joules]
	 */
	private static double[] integrate(HostDynamicWorkload host, double makespan,
			double pIdle, double pMax) {
		double totalMips = host.getTotalMips();
		double mipsTime = 0.0;
		double energy = 0.0;
		double previousTime = 0.0;
		double previousUtil = 0.0;

		for (HostStateHistoryEntry entry : host.getStateHistory()) {
			double t = entry.getTime();
			if (t < previousTime || t > makespan) {
				continue;
			}
			double dt = t - previousTime;
			if (dt > 0) {
				mipsTime += previousUtil * totalMips * dt;
				energy += (pIdle + (pMax - pIdle) * previousUtil) * dt;
			}
			previousTime = t;
			previousUtil = clamp(entry.getAllocatedMips() / totalMips);
		}
		if (makespan > previousTime) {
			double dt = makespan - previousTime;
			mipsTime += previousUtil * totalMips * dt;
			energy += (pIdle + (pMax - pIdle) * previousUtil) * dt;
		}
		return new double[] { mipsTime / (totalMips * makespan), energy };
	}

	/** Idle/max power come from the project's SPECpower model classes. */
	private static double idlePower(Host host) {
		return host.getPeList().get(0).getMips() == Constants.HOST_MIPS[0] ? P_IDLE_G4 : P_IDLE_G5;
	}

	private static double maxPower(Host host) {
		return host.getPeList().get(0).getMips() == Constants.HOST_MIPS[0] ? P_MAX_G4 : P_MAX_G5;
	}

	private static Map<String, Host> getPlacement(VmAllocationPolicy policy) {
		if (policy instanceof FirstFitVmAllocationPolicy) {
			return ((FirstFitVmAllocationPolicy) policy).getPlacementHistory();
		}
		if (policy instanceof BestFitVmAllocationPolicy) {
			return ((BestFitVmAllocationPolicy) policy).getPlacementHistory();
		}
		if (policy instanceof WorstFitVmAllocationPolicy) {
			return ((WorstFitVmAllocationPolicy) policy).getPlacementHistory();
		}
		return null;
	}

	private static double clamp(double value) {
		return value < 0 ? 0 : (value > 1 ? 1 : value);
	}

	private static int countActive(int[] counts) {
		int active = 0;
		for (int c : counts) {
			if (c > 0) {
				active++;
			}
		}
		return active;
	}

	private static double mean(double[] values) {
		double sum = 0;
		for (double v : values) {
			sum += v;
		}
		return sum / values.length;
	}

	private static double std(double[] values) {
		double m = mean(values);
		double sum = 0;
		for (double v : values) {
			sum += (v - m) * (v - m);
		}
		return Math.sqrt(sum / values.length); // population standard deviation
	}

	private static double[] active(List<RunResult> runs) {
		double[] v = new double[runs.size()];
		for (int i = 0; i < v.length; i++) {
			v[i] = runs.get(i).activeHosts;
		}
		return v;
	}

	private static double[] cpu(List<RunResult> runs) {
		double[] v = new double[runs.size()];
		for (int i = 0; i < v.length; i++) {
			v[i] = runs.get(i).avgCpu;
		}
		return v;
	}

	private static double[] mem(List<RunResult> runs) {
		double[] v = new double[runs.size()];
		for (int i = 0; i < v.length; i++) {
			v[i] = runs.get(i).avgMem;
		}
		return v;
	}

	private static double[] energy(List<RunResult> runs) {
		double[] v = new double[runs.size()];
		for (int i = 0; i < v.length; i++) {
			v[i] = runs.get(i).energy;
		}
		return v;
	}

	private static void createDirectory(String path) {
		File dir = new File(path);
		if (!dir.exists()) {
			dir.mkdirs();
		}
	}

	private static class RunResult {
		String policy;
		int seed;
		int activeHosts;
		double avgCpu;
		double stdCpu;
		double avgMem;
		double stdMem;
		double makespan;
		double avgResponse;
		double energy;
		int cloudletsReceived;
		int successful;
		double[] cpuPerHost;
		double[] memPerHost;
		double[] energyPerHost;
	}
}
