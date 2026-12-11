/*
 * Task 4 - Policy C: Worst-Fit VM placement.
 *
 * Eligible hosts are scored by the resources left AFTER placing the VM.
 * The host with the largest score (most remaining resources) is tried first.
 */

package org.cloudbus.cloudsim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class WorstFitVmAllocationPolicy extends VmAllocationPolicy {

	/** VM id -> host currently running it. */
	private Map<String, Host> vmTable;

	/** VM id -> number of PEs used (for deallocation bookkeeping). */
	private Map<String, Integer> usedPes;

	/** Remaining free PEs per host, in host list order. */
	private List<Integer> freePes;

	/** Permanent placement record for verification (not cleared on VM destroy). */
	private Map<String, Host> placementHistory;

	public WorstFitVmAllocationPolicy(List<? extends Host> list) {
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

		final Map<Integer, Double> scores = new HashMap<Integer, Double>();
		List<Host> candidates = new ArrayList<Host>();
		for (Host host : getHostList()) {
			if (isEligible(host, vm)) {
				candidates.add(host);
				scores.put(host.getId(), remainingResourceScore(host, vm));
			}
		}

		// Deterministic order: score descending, then host id ascending.
		Collections.sort(candidates, new Comparator<Host>() {
			@Override
			public int compare(Host a, Host b) {
				int byScore = Double.compare(scores.get(b.getId()), scores.get(a.getId()));
				if (byScore != 0) {
					return byScore;
				}
				return a.getId() < b.getId() ? -1 : (a.getId() == b.getId() ? 0 : 1);
			}
		});

		for (Host host : candidates) {
			if (allocateHostForVm(vm, host)) {
				return true;
			}
		}

		Log.printLine("[WorstFit] No host can accommodate VM #" + vm.getId() + " (" + vm.getMips()
				+ " MIPS, " + vm.getNumberOfPes() + " PE, " + vm.getRam() + " MB RAM)");
		return false;
	}

	/**
	 * Same scoring method as Best-Fit so the two policies are comparable:
	 *   cpuFree = (availableMips - requestedMips) / totalMips
	 *   ramFree = (availableRam - requestedRam) / totalRam
	 *   score   = (cpuFree + ramFree) / 2
	 * Both fractions are clamped to [0, 1]. A LARGER score means more
	 * resources remain, i.e. the roomiest fit.
	 */
	private double remainingResourceScore(Host host, Vm vm) {
		double cpuFree = 0.0;
		if (host.getTotalMips() > 0) {
			cpuFree = clamp((host.getAvailableMips() - vm.getCurrentRequestedTotalMips())
					/ host.getTotalMips());
		}
		double ramFree = 0.0;
		if (host.getRam() > 0) {
			ramFree = clamp((host.getRamProvisioner().getAvailableRam() - vm.getCurrentRequestedRam())
					/ host.getRam());
		}
		return (cpuFree + ramFree) / 2.0;
	}

	private double clamp(double value) {
		if (value < 0.0) {
			return 0.0;
		}
		if (value > 1.0) {
			return 1.0;
		}
		return value;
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

	/** CPU MIPS, RAM, bandwidth, storage and PEs must all be available. */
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
