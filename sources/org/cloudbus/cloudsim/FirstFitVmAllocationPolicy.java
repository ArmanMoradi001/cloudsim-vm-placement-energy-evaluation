/*
 * Task 4 - Policy A: First-Fit VM placement.
 *
 * Hosts are examined in their existing list order; the first host that can
 * accommodate the VM is selected. All placement goes through Host.vmCreate(),
 * so CloudSim's own RAM/BW/PE/storage checks remain authoritative.
 */

package org.cloudbus.cloudsim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FirstFitVmAllocationPolicy extends VmAllocationPolicy {

	/** VM id -> host currently running it. */
	private Map<String, Host> vmTable;

	/** VM id -> number of PEs used (for deallocation bookkeeping). */
	private Map<String, Integer> usedPes;

	/** Remaining free PEs per host, in host list order. */
	private List<Integer> freePes;

	/** Permanent placement record for verification (not cleared on VM destroy). */
	private Map<String, Host> placementHistory;

	public FirstFitVmAllocationPolicy(List<? extends Host> list) {
		super(list);
		setVmTable(new HashMap<String, Host>());
		setUsedPes(new HashMap<String, Integer>());
		setFreePes(new ArrayList<Integer>());
		setPlacementHistory(new LinkedHashMap<String, Host>());
		for (Host host : getHostList()) {
			getFreePes().add(host.getNumberOfPes());
		}
	}

	@Override
	public boolean allocateHostForVm(Vm vm) {
		if (vm == null || getVmTable().containsKey(vm.getUid())) {
			return false;
		}

		// Existing host order: index 0, 1, 2, ... First feasible host wins.
		for (Host host : getHostList()) {
			if (!isEligible(host, vm)) {
				continue;
			}
			if (allocateHostForVm(vm, host)) {
				return true;
			}
		}

		Log.printLine("[FirstFit] No host can accommodate VM #" + vm.getId() + " (" + vm.getMips()
				+ " MIPS, " + vm.getNumberOfPes() + " PE, " + vm.getRam() + " MB RAM)");
		return false;
	}

	@Override
	public boolean allocateHostForVm(Vm vm, Host host) {
		if (vm == null || host == null || getVmTable().containsKey(vm.getUid())) {
			return false;
		}
		if (!isEligible(host, vm) || !host.vmCreate(vm)) {
			return false;
		}

		int idx = getHostList().indexOf(host);
		getVmTable().put(vm.getUid(), host);
		getUsedPes().put(vm.getUid(), vm.getNumberOfPes());
		getPlacementHistory().put(vm.getUid(), host);
		if (idx >= 0) {
			getFreePes().set(idx, getFreePes().get(idx) - vm.getNumberOfPes());
		}
		return true;
	}

	/**
	 * Checks all relevant resource constraints before asking the host to create
	 * the VM. isSuitableForVm() covers CPU MIPS, RAM and bandwidth; storage and
	 * free PEs are checked explicitly.
	 */
	private boolean isEligible(Host host, Vm vm) {
		if (!host.isSuitableForVm(vm)) {
			return false;
		}
		if (host.getStorage() < vm.getSize()) {
			return false;
		}
		if (host.getAvailableMips() < vm.getCurrentRequestedTotalMips()) {
			return false;
		}
		if (host.getRamProvisioner().getAvailableRam() < vm.getCurrentRequestedRam()) {
			return false;
		}
		if (host.getNumberOfFreePes() < vm.getNumberOfPes()) {
			return false;
		}
		return true;
	}

	@Override
	public void deallocateHostForVm(Vm vm) {
		Host host = getVmTable().remove(vm.getUid());
		if (host == null) {
			return;
		}
		int idx = getHostList().indexOf(host);
		Integer pes = getUsedPes().remove(vm.getUid());
		host.vmDestroy(vm);
		if (idx >= 0 && pes != null) {
			getFreePes().set(idx, getFreePes().get(idx) + pes);
		}
	}

	@Override
	public Host getHost(Vm vm) {
		return getVmTable().get(vm.getUid());
	}

	@Override
	public Host getHost(int vmId, int userId) {
		return getVmTable().get(Vm.getUid(userId, vmId));
	}

	@Override
	public List<Map<String, Object>> optimizeAllocation(List<? extends Vm> vmList) {
		return null; // No re-placement / migration in this task.
	}

	public Map<String, Host> getVmTable() {
		return vmTable;
	}

	protected void setVmTable(Map<String, Host> vmTable) {
		this.vmTable = vmTable;
	}

	protected Map<String, Integer> getUsedPes() {
		return usedPes;
	}

	protected void setUsedPes(Map<String, Integer> usedPes) {
		this.usedPes = usedPes;
	}

	protected List<Integer> getFreePes() {
		return freePes;
	}

	protected void setFreePes(List<Integer> freePes) {
		this.freePes = freePes;
	}

	/** Placement record kept for reporting after the simulation ends. */
	public Map<String, Host> getPlacementHistory() {
		return placementHistory;
	}

	protected void setPlacementHistory(Map<String, Host> placementHistory) {
		this.placementHistory = placementHistory;
	}
}
