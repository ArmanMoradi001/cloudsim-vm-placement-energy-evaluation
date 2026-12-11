package org.cloudbus.cloudsim.examples;

/*
 * Scenario: 2 Hosts, 4 VMs, 8 Cloudlets.
 * Both schedulers are SPACE-SHARED:
 *   - Host  -> VmSchedulerSpaceShared   (one VM per PE at a time)
 *   - VM    -> CloudletSchedulerSpaceShared (one Cloudlet per VM at a time)
 */

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedList;
import java.util.List;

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
import org.cloudbus.cloudsim.provisioners.BwProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.PeProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.RamProvisionerSimple;

public class TwoHostsFourVmsEightCloudletsSpaceShared {

	private static final int NUM_HOSTS = 2;
	private static final int PES_PER_HOST = 2;   // 2 PEs/host so all 4 VMs fit under space-sharing
	private static final int NUM_VMS = 4;
	private static final int NUM_CLOUDLETS = 8;

	private static final int HOST_MIPS = 1000;
	private static final int VM_MIPS_SLOW = 250;
	private static final int VM_MIPS_FAST = 500;
	private static final long CLOUDLET_LENGTH = 40000;

	private static List<Vm> vmlist;
	private static List<Cloudlet> cloudletList;

	public static void main(String[] args) {
		Log.printLine("Starting TwoHostsFourVmsEightCloudletsSpaceShared...");

		try {
			// 1. Initialize the simulation
			int numUsers = 1;
			Calendar calendar = Calendar.getInstance();
			boolean traceFlag = false;
			CloudSim.init(numUsers, calendar, traceFlag);

			// 2. Create one datacenter with 2 hosts
			Datacenter datacenter = createDatacenter("Datacenter_0");
			Log.printLine("Created " + datacenter.getName() + " with " + NUM_HOSTS + " hosts");

			// 3. Create broker
			DatacenterBroker broker = createBroker();
			int brokerId = broker.getId();

			// 4. Create 4 VMs, each using a SPACE-SHARED CloudletScheduler
			vmlist = new ArrayList<Vm>();
			for (int i = 0; i < NUM_VMS; i++) {
				int mips = (i % 2 == 0) ? VM_MIPS_SLOW : VM_MIPS_FAST;
				Vm vm = new Vm(i, brokerId, mips, 1, 512, 1000, 10000, "Xen",
						new CloudletSchedulerSpaceShared());
				vmlist.add(vm);
			}
			broker.submitVmList(vmlist);

			// 5. Create 8 cloudlets and bind 2 cloudlets to each VM
			cloudletList = new ArrayList<Cloudlet>();
			UtilizationModel utilizationModel = new UtilizationModelFull();
			for (int i = 0; i < NUM_CLOUDLETS; i++) {
				Cloudlet cloudlet = new Cloudlet(i, CLOUDLET_LENGTH, 1, 300, 300,
						utilizationModel, utilizationModel, utilizationModel);
				cloudlet.setUserId(brokerId);
				cloudletList.add(cloudlet);
			}
			broker.submitCloudletList(cloudletList);
			// bind after submitting, otherwise the broker cannot find the cloudlet
			for (int i = 0; i < NUM_CLOUDLETS; i++) {
				broker.bindCloudletToVm(cloudletList.get(i).getCloudletId(), i % NUM_VMS);
			}

			// 6. Run
			CloudSim.startSimulation();
			List<Cloudlet> results = broker.getCloudletReceivedList();
			CloudSim.stopSimulation();

			// 7. Print results
			printCloudletList(results);
			Log.printLine("TwoHostsFourVmsEightCloudletsSpaceShared finished!");
		} catch (Exception e) {
			e.printStackTrace();
			Log.printLine("The simulation has been terminated due to an unexpected error");
		}
	}

	private static Datacenter createDatacenter(String name) {
		List<Host> hostList = new ArrayList<Host>();

		for (int h = 0; h < NUM_HOSTS; h++) {
			List<Pe> peList = new ArrayList<Pe>();
			for (int p = 0; p < PES_PER_HOST; p++) {
				peList.add(new Pe(p, new PeProvisionerSimple(HOST_MIPS)));
			}
			hostList.add(new Host(
					h,
					new RamProvisionerSimple(2048),
					new BwProvisionerSimple(10000),
					1000000,
					peList,
					new VmSchedulerSpaceShared(peList)));   // SPACE-SHARED host scheduler
		}

		String arch = "x86";
		String os = "Linux";
		String vmm = "Xen";
		double timeZone = 10.0;
		double cost = 3.0;
		double costPerMem = 0.05;
		double costPerStorage = 0.001;
		double costPerBw = 0.0;
		LinkedList<Storage> storageList = new LinkedList<Storage>();

		DatacenterCharacteristics characteristics = new DatacenterCharacteristics(
				arch, os, vmm, hostList, timeZone, cost, costPerMem, costPerStorage, costPerBw);

		Datacenter datacenter = null;
		try {
			datacenter = new Datacenter(name, characteristics,
					new VmAllocationPolicySimple(hostList), storageList, 0);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return datacenter;
	}

	private static DatacenterBroker createBroker() {
		DatacenterBroker broker = null;
		try {
			broker = new DatacenterBroker("Broker");
		} catch (Exception e) {
			e.printStackTrace();
		}
		return broker;
	}

	private static void printCloudletList(List<Cloudlet> list) {
		DecimalFormat dft = new DecimalFormat("###.##");
		Log.printLine();
		Log.printLine("========== OUTPUT ==========");
		Log.printLine("Cloudlet ID | VM ID | Datacenter ID | Status  | Start Time | Finish Time | CPU Time");
		for (Cloudlet cloudlet : list) {
			String status = cloudlet.getCloudletStatus() == Cloudlet.SUCCESS ? "SUCCESS" : "FAILED";
			Log.printLine(
					cloudlet.getCloudletId() + "          | "
					+ cloudlet.getVmId() + "     | "
					+ cloudlet.getResourceId() + "             | "
					+ status + " | "
					+ dft.format(cloudlet.getExecStartTime()) + "       | "
					+ dft.format(cloudlet.getFinishTime()) + "        | "
					+ dft.format(cloudlet.getActualCPUTime()));
		}
		Log.printLine("Total cloudlets received: " + list.size());
	}
}
