package org.cloudbus.cloudsim.examples.evaluation;

/*
 * Task 6 - Question 2: doubling the number of VMs (20 -> 40).
 * Only the VM count changes. Hosts, VM types, cloudlets, seed (8604),
 * policies and all metric definitions are identical to Task 5.
 *
 * Outputs:
 *   results/task6-double-vms.csv        (one row per policy)
 *   results/task6-double-vms-host.csv   (per-host details)
 */

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Calendar;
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

public class DoubleVmExperiment {

	private static final String[] POLICIES = { "first", "best", "worst" };
	private static final int SEED = 8604;

	private static final int NUM_HOSTS = 10;
	private static final int NUM_VMS = 40;        // the only changed parameter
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

	private static final String CSV = "results/task6-double-vms.csv";
	private static final String HOST_CSV = "results/task6-double-vms-host.csv";

	private static final PowerModel POWER_G4 = new PowerModelSpecPowerHpProLiantMl110G4Xeon3040();
	private static final PowerModel POWER_G5 = new PowerModelSpecPowerHpProLiantMl110G5Xeon3075();
	private static final double P_IDLE_G4 = POWER_G4.getPower(0.0);
	private static final double P_MAX_G4 = POWER_G4.getPower(1.0);
	private static final double P_IDLE_G5 = POWER_G5.getPower(0.0);
	private static final double P_MAX_G5 = POWER_G5.getPower(1.0);

	public static void main(String[] args) {
		Log.disable();
		new File("results").mkdirs();

		try {
			PrintWriter csv = new PrintWriter(new FileWriter(CSV));
			PrintWriter hostCsv = new PrintWriter(new FileWriter(HOST_CSV));
			csv.println("Policy,Random Seed,Hosts,VMs Requested,VMs Allocated,Cloudlets Submitted,"
					+ "Active Hosts,Average CPU Utilization (%),CPU Std Dev (%),"
					+ "Average Memory Utilization (%),Memory Std Dev (%),Makespan (s),"
					+ "Average Response Time (s),Total Energy (J),Cloudlets Successful,Cloudlets Failed");
			hostCsv.println("Policy,Random Seed,Host ID,VMs on Host,CPU Utilization (%),"
					+ "Memory Utilization (%),Energy (J)");

			for (String policyName : POLICIES) {
				Result r = run(policyName, SEED);
				csv.printf(Locale.US,
						"%s,%d,%d,%d,%d,%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%d,%d%n",
						r.policy, r.seed, NUM_HOSTS, NUM_VMS, r.vmsAllocated, NUM_CLOUDLETS,
						r.activeHosts, r.avgCpu, r.stdCpu, r.avgMem, r.stdMem,
						r.makespan, r.avgResponse, r.energy, r.successful, r.failed);
				for (int h = 0; h < NUM_HOSTS; h++) {
					hostCsv.printf(Locale.US, "%s,%d,%d,%d,%.4f,%.4f,%.4f%n",
							r.policy, r.seed, h, r.vmCount[h], r.cpuPerHost[h],
							r.memPerHost[h], r.energyPerHost[h]);
				}
				System.out.printf(Locale.US,
						"%-6s seed=%d VMs allocated=%d/%d activeHosts=%d cpu=%.2f%% mem=%.2f%% "
								+ "makespan=%.2fs resp=%.2fs energy=%.2fJ cloudlets=%d/%d%n",
						r.policy, r.seed, r.vmsAllocated, NUM_VMS, r.activeHosts,
						r.avgCpu, r.avgMem, r.makespan, r.avgResponse, r.energy,
						r.successful, NUM_CLOUDLETS);
			}
			csv.close();
			hostCsv.close();
			System.out.println("Results written to " + CSV + " and " + HOST_CSV);
		} catch (IOException e) {
			e.printStackTrace();
			System.exit(1);
		}
	}

	private static Result run(String policyName, int seed) {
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
			hosts.add(new HostDynamicWorkload(i,
					new RamProvisionerSimple(ram),
					new BwProvisionerSimple(Constants.HOST_BW),
					Constants.HOST_STORAGE, peList, new VmSchedulerSpaceShared(peList)));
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

	private static Result computeMetrics(String policyName, int seed, Datacenter datacenter,
			VmAllocationPolicy policy, List<HostDynamicWorkload> hosts,
			List<Vm> vmlist, List<Cloudlet> results) {

		if (datacenter.getHostList().size() != NUM_HOSTS) {
			throw new RuntimeException("Expected 10 hosts");
		}
		if (!datacenter.getVmAllocationPolicy().getClass().getSimpleName()
				.equals(policy.getClass().getSimpleName())) {
			throw new RuntimeException("Wrong policy active in datacenter");
		}

		Map<String, Host> placement = getPlacement(policy);
		if (placement == null) {
			throw new RuntimeException("No placement history");
		}

		Result r = new Result();
		r.policy = policyName;
		r.seed = seed;
		r.vmsAllocated = placement.size();
		if (r.vmsAllocated < NUM_VMS) {
			StringBuilder failedVms = new StringBuilder();
			for (Vm vm : vmlist) {
				if (placement.get(vm.getUid()) == null) {
					failedVms.append(vm.getId()).append(' ');
				}
			}
			System.out.println("WARNING " + policyName + ": unallocated VM ids: " + failedVms);
		}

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
		r.failed = results.size() - r.successful;
		r.makespan = results.isEmpty() ? 0 : latestFinish - earliestSubmission;
		r.avgResponse = r.successful == 0 ? 0 : totalResponse / r.successful;

		int[] vmCount = new int[NUM_HOSTS];
		double[] allocatedRam = new double[NUM_HOSTS];
		double[] allocatedMips = new double[NUM_HOSTS];
		for (Vm vm : vmlist) {
			Host host = placement.get(vm.getUid());
			if (host == null) {
				continue;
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
				continue; // inactive host: powered off in this model
			}
			double[] integrated = integrate(host, r.makespan,
					host.getPeList().get(0).getMips() == Constants.HOST_MIPS[0]
							? P_IDLE_G4 : P_IDLE_G5,
					host.getPeList().get(0).getMips() == Constants.HOST_MIPS[0]
							? P_MAX_G4 : P_MAX_G5);
			cpu[h] = 100.0 * integrated[0];
			energyPerHost[h] = integrated[1];
			r.energy += integrated[1];
		}
		r.activeHosts = 0;
		for (int c : vmCount) {
			if (c > 0) {
				r.activeHosts++;
			}
		}
		r.avgCpu = mean(cpu);
		r.stdCpu = std(cpu);
		r.avgMem = mean(mem);
		r.stdMem = std(mem);
		r.vmCount = vmCount;
		r.cpuPerHost = cpu;
		r.memPerHost = mem;
		r.energyPerHost = energyPerHost;
		return r;
	}

	/** Same time-weighted integration and linear power model as Task 5. */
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
			previousUtil = Math.max(0, Math.min(1, entry.getAllocatedMips() / totalMips));
		}
		if (makespan > previousTime) {
			double dt = makespan - previousTime;
			mipsTime += previousUtil * totalMips * dt;
			energy += (pIdle + (pMax - pIdle) * previousUtil) * dt;
		}
		return new double[] { mipsTime / (totalMips * makespan), energy };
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
		return Math.sqrt(sum / values.length);
	}

	private static class Result {
		String policy;
		int seed;
		int vmsAllocated;
		int activeHosts;
		double avgCpu;
		double stdCpu;
		double avgMem;
		double stdMem;
		double makespan;
		double avgResponse;
		double energy;
		int successful;
		int failed;
		int[] vmCount;
		double[] cpuPerHost;
		double[] memPerHost;
		double[] energyPerHost;
	}
}
