package org.cloudbus.cloudsim.examples.placement;

/*
 * Task 4 - small standalone test of the "no suitable host" path and of
 * deallocation bookkeeping for all three placement policies.
 */

import java.util.ArrayList;
import java.util.List;

import org.cloudbus.cloudsim.BestFitVmAllocationPolicy;
import org.cloudbus.cloudsim.CloudletSchedulerSpaceShared;
import org.cloudbus.cloudsim.FirstFitVmAllocationPolicy;
import org.cloudbus.cloudsim.Host;
import org.cloudbus.cloudsim.Log;
import org.cloudbus.cloudsim.Pe;
import org.cloudbus.cloudsim.Vm;
import org.cloudbus.cloudsim.VmAllocationPolicy;
import org.cloudbus.cloudsim.VmSchedulerSpaceShared;
import org.cloudbus.cloudsim.WorstFitVmAllocationPolicy;
import org.cloudbus.cloudsim.provisioners.BwProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.PeProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.RamProvisionerSimple;

public class PlacementPolicySelfTest {

	public static void main(String[] args) {
		List<Host> hosts = new ArrayList<Host>();
		List<Pe> peList = new ArrayList<Pe>();
		peList.add(new Pe(0, new PeProvisionerSimple(1000)));
		hosts.add(new Host(0, new RamProvisionerSimple(256),
				new BwProvisionerSimple(1000), 100, peList,
				new VmSchedulerSpaceShared(peList)));

		VmAllocationPolicy[] policies = {
				new FirstFitVmAllocationPolicy(hosts),
				new BestFitVmAllocationPolicy(hosts),
				new WorstFitVmAllocationPolicy(hosts) };

		for (VmAllocationPolicy policy : policies) {
			String name = policy.getClass().getSimpleName();

			// Too large: 2500 MIPS > 1000 MIPS PE capacity, 512 MB > 256 MB RAM.
			Vm tooBig = new Vm(0, 1, 2500, 1, 512, 100, 10, "Xen",
					new CloudletSchedulerSpaceShared());
			boolean oversizedResult = policy.allocateHostForVm(tooBig);

			// Fits exactly within all host capacities.
			Vm fits = new Vm(1, 1, 500, 1, 128, 100, 10, "Xen",
					new CloudletSchedulerSpaceShared());
			boolean fittingResult = policy.allocateHostForVm(fits);
			Host hostBefore = policy.getHost(fits);
			policy.deallocateHostForVm(fits);
			Host hostAfter = policy.getHost(fits);

			boolean pass = !oversizedResult && fittingResult && hostBefore != null && hostAfter == null;
			Log.printLine(name + ": oversized rejected=" + !oversizedResult
					+ ", fitting accepted=" + fittingResult
					+ ", deallocated=" + (hostAfter == null)
					+ " -> " + (pass ? "PASS" : "FAIL"));
			if (!pass) {
				System.exit(1);
			}
		}
		Log.printLine("All placement-policy self-tests passed.");
	}
}
