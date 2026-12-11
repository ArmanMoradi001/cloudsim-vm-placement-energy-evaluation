package org.cloudbus.cloudsim.examples;

/*
 * Task 3 - Personalized Datacenter (student number ...8604)
 *
 * 2 Hosts types (5 + 5), 20 VMs in 3 categories, 100 Cloudlets.
 * All VM and Cloudlet parameters are reused from the existing project:
 *   examples/org/cloudbus/cloudsim/examples/power/Constants.java
 *   examples/org/cloudbus/cloudsim/examples/CloudSimExample1.java
 */

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;

import org.cloudbus.cloudsim.Cloudlet;
import org.cloudbus.cloudsim.CloudletSchedulerSpaceShared;
import org.cloudbus.cloudsim.Datacenter;
import org.cloudbus.cloudsim.DatacenterBroker;
import org.cloudbus.cloudsim.DatacenterCharacteristics;
import org.cloudbus.cloudsim.Host;
import org.cloudbus.cloudsim.Log;
import org.cloudbus.cloudsim.Pe;
import org.cloudbus.cloudsim.Storage;
import org.cloudbus.cloudsim.UtilizationModel;
import org.cloudbus.cloudsim.UtilizationModelFull;
import org.cloudbus.cloudsim.Vm;
import org.cloudbus.cloudsim.VmAllocationPolicySimple;
import org.cloudbus.cloudsim.VmSchedulerSpaceShared;
import org.cloudbus.cloudsim.core.CloudSim;
import org.cloudbus.cloudsim.examples.power.Constants;
import org.cloudbus.cloudsim.provisioners.BwProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.PeProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.RamProvisionerSimple;

public class PersonalizedDatacenter8604 {

	// Personalized parameters (student number ends in 8604)
	private static final int SEED = 8604;
	private static final int NUM_HOSTS = 10;
	private static final int NUM_VMS = 20;
	private static final int NUM_CLOUDLETS = 100;

	// Host heterogeneity required by the task
	private static final int SMALL_HOST_COUNT = 5;
	private static final int SMALL_HOST_PES = 8;
	private static final int LARGE_HOST_PES = 16;
	private static final int SMALL_HOST_RAM = 32 * 1024;  // 32 GB in MB
	private static final int LARGE_HOST_RAM = 64 * 1024;  // 64 GB in MB

	// Cloudlet values reused from CloudSimExample1 (the project's basic examples)
	private static final long FILE_SIZE = 300;
	private static final long OUTPUT_SIZE = 300;
	private static final int CLOUDLET_PES = 1;
	private static final int MIN_CLOUDLET_LENGTH = 20000;
	private static final int MAX_CLOUDLET_LENGTH = 60000;

	// VM categories mapped to the instance types defined in power/Constants.java:
	//   Small  = "Small Instance"          -> index 2: 1000 MIPS, 1 PE, 1740 MB
	//   Medium = "High-CPU Medium Instance"-> index 0: 2500 MIPS, 1 PE,  870 MB
	//   Large  = "Extra Large Instance"    -> index 1: 2000 MIPS, 1 PE, 1740 MB
	private static final String[] VM_TYPE_NAMES = { "Small", "Medium", "Large" };
	private static final int[] VM_TYPE_INDEX = { 2, 0, 1 };

	public static void main(String[] args) {
		Log.printLine("Starting PersonalizedDatacenter8604 (seed=" + SEED + ")...");

		try {
			// 1. Initialize CloudSim
			CloudSim.init(1, Calendar.getInstance(), false);

			// 2. Datacenter with 10 heterogeneous hosts
			Datacenter datacenter = createDatacenter("PersonalizedDatacenter_8604");
			List<Host> hosts = datacenter.getHostList();

			// 3. Broker
			DatacenterBroker broker = createBroker();
			int brokerId = broker.getId();

			// 4. 20 VMs, round-robin over the 3 categories
			List<Vm> vmlist = createVmList(brokerId);

			// 5. 100 cloudlets with reproducible random lengths
			Random random = new Random(SEED);
			List<Cloudlet> cloudletList = createCloudletList(brokerId, random);

			// Submit VMs first, then cloudlets, then bind (binding needs submitted cloudlets)
			broker.submitVmList(vmlist);
			broker.submitCloudletList(cloudletList);
			for (int i = 0; i < cloudletList.size(); i++) {
				broker.bindCloudletToVm(cloudletList.get(i).getCloudletId(), i % NUM_VMS);
			}

			// 6. Run the simulation
			CloudSim.startSimulation();
			List<Cloudlet> results = broker.getCloudletReceivedList();
			CloudSim.stopSimulation();

			// 7. Verification and results
			printConfiguration(hosts, vmlist, cloudletList);
			printResults(results);
		} catch (Exception e) {
			e.printStackTrace();
			Log.printLine("The simulation has been terminated due to an unexpected error");
		}
	}

	private static Datacenter createDatacenter(String name) {
		List<Host> hostList = new ArrayList<Host>();

		for (int i = 0; i < NUM_HOSTS; i++) {
			boolean isSmallHost = i < SMALL_HOST_COUNT;
			int pes = isSmallHost ? SMALL_HOST_PES : LARGE_HOST_PES;
			int ram = isSmallHost ? SMALL_HOST_RAM : LARGE_HOST_RAM;
			int mips = isSmallHost ? Constants.HOST_MIPS[0] : Constants.HOST_MIPS[1];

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

		DatacenterCharacteristics characteristics = new DatacenterCharacteristics(
				"x86", "Linux", "Xen", hostList,
				10.0, 3.0, 0.05, 0.001, 0.0);

		Datacenter datacenter = null;
		try {
			datacenter = new Datacenter(name, characteristics,
					new VmAllocationPolicySimple(hostList), new LinkedList<Storage>(), 0);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return datacenter;
	}

	private static DatacenterBroker createBroker() {
		try {
			return new DatacenterBroker("Broker_8604");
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
					i,
					brokerId,
					Constants.VM_MIPS[typeIndex],
					Constants.VM_PES[typeIndex],
					Constants.VM_RAM[typeIndex],
					Constants.VM_BW,
					Constants.VM_SIZE,
					"Xen",
					new CloudletSchedulerSpaceShared()));
		}
		return vmlist;
	}

	private static List<Cloudlet> createCloudletList(int brokerId, Random random) {
		List<Cloudlet> cloudletList = new ArrayList<Cloudlet>();
		UtilizationModel utilizationModel = new UtilizationModelFull();

		for (int i = 0; i < NUM_CLOUDLETS; i++) {
			long length = MIN_CLOUDLET_LENGTH
					+ random.nextInt(MAX_CLOUDLET_LENGTH - MIN_CLOUDLET_LENGTH + 1);
			Cloudlet cloudlet = new Cloudlet(i, length, CLOUDLET_PES, FILE_SIZE, OUTPUT_SIZE,
					utilizationModel, utilizationModel, utilizationModel);
			cloudlet.setUserId(brokerId);
			cloudletList.add(cloudlet);
		}
		return cloudletList;
	}

	private static void printConfiguration(List<Host> hosts, List<Vm> vmlist,
			List<Cloudlet> cloudletList) {
		Log.printLine();
		Log.printLine("========== VERIFICATION ==========");
		Log.printLine("Random seed              : " + SEED);
		Log.printLine("Hosts                    : " + hosts.size());
		Log.printLine("VMs                      : " + vmlist.size());
		Log.printLine("Cloudlets submitted      : " + cloudletList.size());

		for (int i = 0; i < hosts.size(); i++) {
			Host host = hosts.get(i);
			Log.printLine("  Host " + host.getId() + ": " + host.getNumberOfPes()
					+ " PEs x " + host.getPeList().get(0).getPeProvisioner().getMips()
					+ " MIPS, " + host.getRam() + " MB RAM, "
					+ host.getBw() + " BW, " + host.getStorage() + " storage");
		}

		int[] categoryCounts = new int[VM_TYPE_NAMES.length];
		Log.printLine("VM categories (project specs from power/Constants.java):");
		for (Vm vm : vmlist) {
			String category = VM_TYPE_NAMES[vm.getId() % VM_TYPE_NAMES.length];
			categoryCounts[vm.getId() % VM_TYPE_NAMES.length]++;
			Log.printLine("  VM " + vm.getId() + ": " + category
					+ " -> " + vm.getMips() + " MIPS, " + vm.getNumberOfPes()
					+ " PE, " + vm.getRam() + " MB RAM");
		}
		for (int i = 0; i < VM_TYPE_NAMES.length; i++) {
			Log.printLine("  " + VM_TYPE_NAMES[i] + " VMs: " + categoryCounts[i]);
		}

		Log.print("First 5 cloudlet lengths: ");
		for (int i = 0; i < 5; i++) {
			Log.print(cloudletList.get(i).getCloudletLength() + " ");
		}
		Log.printLine();
	}

	private static void printResults(List<Cloudlet> results) {
		DecimalFormat dft = new DecimalFormat("###.##");
		int successful = 0;

		Log.printLine();
		Log.printLine("========== CLOUDLET RESULTS ==========");
		Log.printLine("Cloudlet ID | VM ID | Length (MI) | Status  | Start Time | Finish Time | CPU Time");
		for (Cloudlet cloudlet : results) {
			boolean ok = cloudlet.getCloudletStatus() == Cloudlet.SUCCESS;
			if (ok) {
				successful++;
			}
			Log.printLine(
					cloudlet.getCloudletId() + "          | "
					+ cloudlet.getVmId() + "     | "
					+ cloudlet.getCloudletLength() + "       | "
					+ (ok ? "SUCCESS" : "FAILED") + " | "
					+ dft.format(cloudlet.getExecStartTime()) + "       | "
					+ dft.format(cloudlet.getFinishTime()) + "        | "
					+ dft.format(cloudlet.getActualCPUTime()));
		}
		Log.printLine("Cloudlets received: " + results.size()
				+ ", successful: " + successful + ", failed: " + (results.size() - successful));
		Log.printLine("PersonalizedDatacenter8604 finished!");
	}
}
