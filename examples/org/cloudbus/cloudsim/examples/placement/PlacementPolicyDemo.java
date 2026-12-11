package org.cloudbus.cloudsim.examples.placement;

/*
 * Task 4 - demonstration of the three placement policies on the unchanged
 * personalized configuration of Task 3 (seed 8604, 10 hosts, 20 VMs,
 * 100 cloudlets). Usage: <first|best|worst>
 */

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;

import org.cloudbus.cloudsim.BestFitVmAllocationPolicy;
import org.cloudbus.cloudsim.Cloudlet;
import org.cloudbus.cloudsim.CloudletSchedulerSpaceShared;
import org.cloudbus.cloudsim.Datacenter;
import org.cloudbus.cloudsim.DatacenterBroker;
import org.cloudbus.cloudsim.DatacenterCharacteristics;
import org.cloudbus.cloudsim.FirstFitVmAllocationPolicy;
import org.cloudbus.cloudsim.Host;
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
import org.cloudbus.cloudsim.provisioners.BwProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.PeProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.RamProvisionerSimple;

public class PlacementPolicyDemo {

	private static final int SEED = 8604;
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

	private static final String[] VM_TYPE_NAMES = { "Small", "Medium", "Large" };
	private static final int[] VM_TYPE_INDEX = { 2, 0, 1 };

	public static void main(String[] args) {
		String policyName = args.length > 0 ? args[0] : "first";
		Log.printLine("=== PlacementPolicyDemo: " + policyName + " (seed=" + SEED + ") ===");

		try {
			CloudSim.init(1, Calendar.getInstance(), false);

			List<Host> hostList = createHostList();
			VmAllocationPolicy policy = createPolicy(policyName, hostList);
			Datacenter datacenter = createDatacenter("Datacenter_" + policyName, hostList, policy);

			DatacenterBroker broker = new DatacenterBroker("Broker_" + policyName);
			int brokerId = broker.getId();

			List<Vm> vmlist = createVmList(brokerId);
			List<Cloudlet> cloudletList = createCloudletList(brokerId, new Random(SEED));

			broker.submitVmList(vmlist);
			broker.submitCloudletList(cloudletList);
			for (int i = 0; i < cloudletList.size(); i++) {
				broker.bindCloudletToVm(cloudletList.get(i).getCloudletId(), i % NUM_VMS);
			}

			CloudSim.startSimulation();
			List<Cloudlet> results = broker.getCloudletReceivedList();
			CloudSim.stopSimulation();

			printSummary(policyName, datacenter, policy, vmlist, results);
		} catch (Exception e) {
			e.printStackTrace();
			Log.printLine("Simulation failed: " + e.getMessage());
		}
	}

	private static VmAllocationPolicy createPolicy(String name, List<Host> hostList) {
		if ("best".equalsIgnoreCase(name)) {
			return new BestFitVmAllocationPolicy(hostList);
		}
		if ("worst".equalsIgnoreCase(name)) {
			return new WorstFitVmAllocationPolicy(hostList);
		}
		return new FirstFitVmAllocationPolicy(hostList);
	}

	private static List<Host> createHostList() {
		List<Host> hostList = new ArrayList<Host>();
		for (int i = 0; i < NUM_HOSTS; i++) {
			boolean isSmall = i < SMALL_HOST_COUNT;
			int pes = isSmall ? SMALL_HOST_PES : LARGE_HOST_PES;
			int ram = isSmall ? SMALL_HOST_RAM : LARGE_HOST_RAM;
			int mips = isSmall ? Constants.HOST_MIPS[0] : Constants.HOST_MIPS[1];

			List<Pe> peList = new ArrayList<Pe>();
			for (int j = 0; j < pes; j++) {
				peList.add(new Pe(j, new PeProvisionerSimple(mips)));
			}
			hostList.add(new Host(
					i,
					new RamProvisionerSimple(ram),
					new BwProvisionerSimple(Constants.HOST_BW),
					Constants.HOST_STORAGE,
					peList,
					new VmSchedulerSpaceShared(peList)));
		}
		return hostList;
	}

	private static Datacenter createDatacenter(String name, List<Host> hostList,
			VmAllocationPolicy policy) {
		DatacenterCharacteristics characteristics = new DatacenterCharacteristics(
				"x86", "Linux", "Xen", hostList, 10.0, 3.0, 0.05, 0.001, 0.0);
		try {
			return new Datacenter(name, characteristics, policy,
					new LinkedList<Storage>(), 0);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	private static List<Vm> createVmList(int brokerId) {
		List<Vm> vmlist = new ArrayList<Vm>();
		for (int i = 0; i < NUM_VMS; i++) {
			int typeIndex = VM_TYPE_INDEX[i % VM_TYPE_INDEX.length];
			vmlist.add(new Vm(
					i, brokerId,
					Constants.VM_MIPS[typeIndex],
					Constants.VM_PES[typeIndex],
					Constants.VM_RAM[typeIndex],
					Constants.VM_BW, Constants.VM_SIZE, "Xen",
					new CloudletSchedulerSpaceShared()));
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

	private static void printSummary(String policyName, Datacenter datacenter,
			VmAllocationPolicy policy, List<Vm> vmlist, List<Cloudlet> results) {
		int successful = 0;
		for (Cloudlet cloudlet : results) {
			if (cloudlet.getCloudletStatus() == Cloudlet.SUCCESS) {
				successful++;
			}
		}

		Log.printLine();
		Log.printLine("========== POLICY SUMMARY ==========");
		Log.printLine("Requested policy           : " + policyName);
		Log.printLine("Policy class in datacenter : "
				+ datacenter.getVmAllocationPolicy().getClass().getSimpleName());
		Log.printLine("Random seed                : " + SEED);
		Log.printLine("Hosts                      : " + datacenter.getHostList().size());
		Log.printLine("VMs                        : " + vmlist.size());
		Log.printLine("Cloudlets received         : " + results.size());
		Log.printLine("Cloudlets successful/failed: " + successful + "/" + (results.size() - successful));

		// The placement history survives VM destruction at the end of the run.
		java.util.Map<String, Host> placement = null;
		if (policy instanceof FirstFitVmAllocationPolicy) {
			placement = ((FirstFitVmAllocationPolicy) policy).getPlacementHistory();
		} else if (policy instanceof BestFitVmAllocationPolicy) {
			placement = ((BestFitVmAllocationPolicy) policy).getPlacementHistory();
		} else if (policy instanceof WorstFitVmAllocationPolicy) {
			placement = ((WorstFitVmAllocationPolicy) policy).getPlacementHistory();
		}
		if (placement == null) {
			Log.printLine("ERROR: no placement history available");
			return;
		}

		Log.printLine("VMs allocated              : " + placement.size());
		Log.printLine("VMs per host (VM id : type):");
		boolean capacityViolation = false;
		for (Host host : datacenter.getHostList()) {
			List<String> placed = new ArrayList<String>();
			int usedRam = 0;
			double usedMips = 0;
			for (Vm vm : vmlist) {
				if (host.equals(placement.get(vm.getUid()))) {
					placed.add(vm.getId() + ":" + VM_TYPE_NAMES[vm.getId() % VM_TYPE_NAMES.length]);
					usedRam += vm.getRam();
					usedMips += vm.getMips();
				}
			}
			if (usedRam > host.getRam() || usedMips > host.getTotalMips()) {
				capacityViolation = true;
			}
			Log.printLine("  Host " + host.getId() + " (" + host.getNumberOfPes() + " PEs, "
					+ host.getRam() + " MB, " + host.getTotalMips() + " MIPS): "
					+ placed.size() + " VMs " + placed
					+ " | used RAM=" + usedRam + " MB, used MIPS=" + usedMips);
		}
		Log.printLine("Capacity violations detected: " + (capacityViolation ? "YES" : "NO"));

		DecimalFormat dft = new DecimalFormat("###.##");
		double lastFinish = 0;
		for (Cloudlet cloudlet : results) {
			lastFinish = Math.max(lastFinish, cloudlet.getFinishTime());
		}
		Log.printLine("Simulation finish time     : " + dft.format(lastFinish));
		Log.printLine("========== END SUMMARY ==========");
	}
}
