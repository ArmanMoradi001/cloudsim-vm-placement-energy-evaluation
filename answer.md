# Part 1 — Basic Modeling

## Task 3 — Personalized Datacenter

### 1. Personalized parameters and their calculations

Student number: `1404019358604` — last four digits: **8604**.

| Parameter | Formula | Calculation | Value |
|---|---|---|---|
| Random seed | last four digits | — | **8604** |
| Hosts | `10 + (8604 mod 6) × 2` | `8604 mod 6 = 0` → `10 + 0×2` | **10** |
| VMs | `Hosts × (2 + (8604 mod 3))` | `8604 mod 3 = 0` → `10 × (2+0)` | **20** |
| Cloudlets | `VMs × (5 + (8604 mod 4))` | `8604 mod 4 = 0` → `20 × (5+0)` | **100** |

All three moduli are zero, so this student number yields the base values of the formulas.

### 2. Host configuration and heterogeneity

The datacenter contains exactly **10 hosts** in two groups of five:

| Host group | Count | PEs (cores) | RAM | MIPS per PE | Source of MIPS |
|---|---|---|---|---|---|
| Group A (hosts 0–4) | 5 | 8 | 32 GB = 32768 MB | 1860 | `Constants.HOST_MIPS[0]` (HP ProLiant ML110 G4, Xeon 3040) |
| Group B (hosts 5–9) | 5 | 16 | 64 GB = 65536 MB | 2660 | `Constants.HOST_MIPS[1]` (HP ProLiant ML110 G5, Xeon 3075) |

Shared host settings, reused from `examples/org/cloudbus/cloudsim/examples/power/Constants.java`: bandwidth `HOST_BW = 1000000` (1 Gbit/s), storage `HOST_STORAGE = 1000000`, and `PeProvisionerSimple` for every `Pe`. Each host uses `VmSchedulerSpaceShared`, consistent with the SpaceShared setup from Task 2. The datacenter uses `VmAllocationPolicySimple`, `arch = x86`, `os = Linux`, `vmm = Xen`, time zone 10.0 and the standard project costs (3.0, 0.05, 0.001, 0.0).

Observed placement: `VmAllocationPolicySimple` sorted the hosts by PE count, so all 20 VMs were placed on the 16-core hosts 5–9 (4 VMs per host), while the eight-core hosts 0–4 remained unused.

### 3. VM categories and their exact specifications from the project

The project does not define a class literally named Small/Medium/Large. Its authoritative instance-type table is in `examples/org/cloudbus/cloudsim/examples/power/Constants.java` (lines 41–45), where the comment names EC2-style instance types. The three requested categories are mapped to the three named entries of that table (the fourth entry, "Micro", is not used):

| Category | Named type in project comment | Project array index | MIPS | PEs | RAM (MB) |
|---|---|---|---|---|---|
| Small | Small Instance | `VM_MIPS[2]`, `VM_PES[2]`, `VM_RAM[2]` | 1000 | 1 | 1740 |
| Medium | High-CPU Medium Instance | `VM_MIPS[0]`, `VM_PES[0]`, `VM_RAM[0]` | 2500 | 1 | 870 |
| Large | Extra Large Instance | `VM_MIPS[1]`, `VM_PES[1]`, `VM_RAM[1]` | 2000 | 1 | 1740 |

No values were invented. Other VM values are also taken from that file: `VM_BW = 100000` (100 Mbit/s), `VM_SIZE = 2500` (2.5 GB), VMM `Xen`. The VM scheduler inside each VM is `CloudletSchedulerSpaceShared`, continuing the setup of Task 2. The 20 VMs are assigned round-robin by `id % 3`, giving **7 Small, 7 Medium and 6 Large** VMs.

Note: "Medium" has more MIPS than "Large" because the project's High-CPU Medium instance has 2.5 EC2 compute units versus 2.0 for the Extra Large instance; this is a property of the project's own table, not a typo in the simulation.

### 4. Cloudlet configuration and random seed

- **100 Cloudlets**, submitted to the broker; cloudlet *i* is bound to VM *i % 20* (5 cloudlets per VM).
- Lengths are generated with `new Random(8604)` (java.util.Random), uniformly within **20000–60000 MI**. The range is an implementation choice; the project fixes the other Cloudlet parameters.
- File size **300**, output size **300**, **1 PE** (`Constants.CLOUDLET_PES = 1` and the values used by `CloudSimExample1`), and `UtilizationModelFull` for CPU, input and output.
- Reproducibility check: a second run produced identical lengths — first five lengths: **29440, 21275, 42608, 28251, 50584** MI.

### 5. Explanation of the components

- **Datacenter** — the infrastructure provider. It owns the 10 hosts, the allocation policy (`VmAllocationPolicySimple`), storage list and cost/characteristics metadata; it creates VMs when the broker requests them.
- **Host** — a physical machine with a fixed amount of RAM, bandwidth, storage and a list of PEs. Its `VmSchedulerSpaceShared` assigns whole PEs to VMs (no CPU sharing between VMs).
- **VM** — a virtual machine hosted on one host, defined by MIPS, PE count, RAM, bandwidth, image size, VMM and a `CloudletScheduler`. It executes the cloudlets assigned to it.
- **Cloudlet** — a task (job) with a length in MI, PE requirement, file/output sizes and utilization models. Its status, VM ID, start and finish times are read from the `Cloudlet` object after the simulation.
- **Broker** — the user proxy. It discovers the datacenter, submits the VM list and cloudlet list, binds each cloudlet to a specific VM, and collects the finished cloudlets.

The event flow is: `CloudSim.init()` → create datacenter and broker → submit VMs and cloudlets → `bindCloudletToVm()` → `CloudSim.startSimulation()` → collect results → `CloudSim.stopSimulation()`.

### 6. Implementation details and Java source file name

- New file: `examples/org/cloudbus/cloudsim/examples/PersonalizedDatacenter8604.java`
- Class: `org.cloudbus.cloudsim.examples.PersonalizedDatacenter8604`
- It does not modify `TwoHostsFourVmsEightCloudletsSpaceShared.java` (Task 2) or any project source; that example still compiles and runs unchanged.
- Important API detail: `bindCloudletToVm()` must be called **after** `submitCloudletList()`, otherwise the broker cannot find the cloudlet and throws a `NullPointerException`.
- The program prints a `VERIFICATION` block (seed, counts of hosts/VMs/cloudlets, full host and VM configuration, per-category counts, first five lengths) and a results table with Cloudlet ID, VM ID, length, status, start time, finish time and CPU time.

### 7. How to run the simulation

In VS Code: open the file and click the **▶ Run Java** button (or right-click → **Run Java**). Use the JDK provided by the Java extension if VS Code asks for a runtime; the system `java` on PATH is only a JRE 21.

From a terminal in the project root:

```bash
JAVA_HOME=/home/neo/.vscode/extensions/redhat.java-1.58.0-linux-x64/jre/25.0.4.1-linux-x86_64
$JAVA_HOME/bin/javac -cp "jars/*" -d classes examples/org/cloudbus/cloudsim/examples/PersonalizedDatacenter8604.java
$JAVA_HOME/bin/java -cp "jars/*:classes" org.cloudbus.cloudsim.examples.PersonalizedDatacenter8604
```

### 8. Actual execution results and brief explanation

The program was executed twice successfully (exit code 0), with identical results. Verified output:

```
Random seed              : 8604
Hosts                    : 10
VMs                      : 20
Cloudlets submitted      : 100
Small VMs: 7
Medium VMs: 7
Large VMs: 6
First 5 cloudlet lengths: 29440 21275 42608 28251 50584
Cloudlets received: 100, successful: 100, failed: 0
```

Sample of the printed result table (earliest cloudlets):

| Cloudlet ID | VM ID | Length (MI) | Status | Start (s) | Finish (s) | CPU time (s) |
|---|---|---|---|---|---|---|
| 1 | 1 | 21275 | SUCCESS | 0.1 | 8.61 | 8.51 |
| 19 | 19 | 22146 | SUCCESS | 0.1 | 8.96 | 8.86 |
| 16 | 16 | 25149 | SUCCESS | 0.1 | 10.16 | 10.06 |
| 11 | 11 | 21541 | SUCCESS | 0.1 | 10.87 | 10.77 |
| 5 | 5 | 28267 | SUCCESS | 0.1 | 14.23 | 14.13 |
| 13 | 13 | 40734 | SUCCESS | 0.1 | 16.39 | 16.29 |
| 7 | 7 | 43067 | SUCCESS | 0.1 | 17.33 | 17.23 |
| 21 | 1 | 23303 | SUCCESS | 8.61 | 17.93 | 9.32 |

The last cloudlet to finish was Cloudlet 89 on VM 9 (start 194.14 s, finish 245.27 s), so the simulated makespan was **245.27 s**. All 20 VMs were created at t = 0.1 s and all 100 cloudlets started at t = 0.1 s or later.

Explanation: each VM runs one cloudlet at a time (`CloudletSchedulerSpaceShared`), so the five cloudlets bound to a VM execute sequentially; the next one starts exactly when the previous one finishes (e.g. cloudlet 21 starts at 8.61 s, the finish time of cloudlet 1 on the same VM). Execution time is approximately `length / VM MIPS`, e.g. `21275 / 2500 ≈ 8.51 s` for cloudlet 1 on the 2500-MIPS Medium VM 1. Because 20 VMs fit on the 16-core hosts, they run concurrently and the total time is determined by the slowest chain of five cloudlets, not by the sum of all 100 runtimes.

### 9. Implementation issues and limitations encountered

1. The machine has only a JRE (`java`) on PATH; compilation used the JDK bundled with the VS Code Java extension (`redhat.java-1.58.0`). Running the class with the JRE 21 fails with `UnsupportedClassVersionError` because the bundled JDK 25 emits newer class files.
2. The `pom.xml` declares no dependencies; the earlier Tasks 1–2 step of placing `commons-math3-3.0.jar` in `jars/` was retained so the Ant classpath is complete, although this basic scenario does not call the power-package math utilities.
3. The project defines **four** EC2-derived VM instance types, not three named Small/Medium/Large types. The mapping in section 3 was chosen from the project's own type names and is documented above; no specs were invented.
4. The Cloudlet length range (20000–60000 MI) is not specified by the project, so a reproducible range around the 40000 MI used in `CloudSimExample1` was selected.
5. Both schedulers remain SpaceShared, as in Task 2. No power-aware modeling, network topology, migration or First-Fit/Best-Fit/Worst-Fit allocation is implemented here — those are separate later tasks.

---

# Part 2 — VM Placement Policies

## Task 4 — Implementation of Placement Policies

### Inspection performed before coding

- CloudSim version is **3.0.3**. `VmAllocationPolicy` (in `sources/org/cloudbus/cloudsim/`) is an abstract class requiring `allocateHostForVm(Vm)`, `allocateHostForVm(Vm, Host)`, `deallocateHostForVm(Vm)`, `getHost(Vm)`, `getHost(int, int)` and `optimizeAllocation(List)`.
- The existing `VmAllocationPolicySimple` selects the host with the **most free PEs**; its bookkeeping uses `vmTable`, `usedPes` and `freePes`. The caller is `Datacenter.processVmCreate()`, which invokes `getVmAllocationPolicy().allocateHostForVm(vm)`.
- `Host.vmCreate(vm)` is the authoritative allocation operation: it checks storage, then RAM, then bandwidth, then MIPS/PE allocation through `VmScheduler`, and rolls back earlier allocations if a later step fails. `Host.isSuitableForVm(vm)` pre-checks CPU MIPS, RAM and bandwidth but **not** storage.
- Resource specs used are the unchanged Task 3 ones: 5 hosts with 8 PEs × 1860 MIPS and 32768 MB RAM, 5 hosts with 16 PEs × 2660 MIPS and 65536 MB RAM; VMs of 1000/2500/2000 MIPS with 1 PE and 1740/870/1740 MB RAM; bandwidth 1000000 (host) and 100000 (VM); storage 1000000 (host) and 2500 (VM).
- Because `VmSchedulerSpaceShared` requires one whole PE whose capacity is at least the VM's requested MIPS, the 2500-MIPS and 2000-MIPS VMs are only eligible for the 2660-MIPS hosts (5–9); the 1860-MIPS hosts (0–4) can only accept the 1000-MIPS Small VMs.

### A. First-Fit

**Explanation.** Hosts are examined in their existing list order (host 0 → host 9). The first host that satisfies all resource constraints is selected. If none qualifies, the method logs a message and returns `false`; no exception is thrown and no partial allocation remains.

**Pseudocode.**
```
allocateHostForVm(vm):
    if vm is null or vm already placed: return false
    for host in hostList (in order):
        if eligible(host, vm) and allocateHostForVm(vm, host): return true
    log "no host can accommodate VM"; return false

eligible(host, vm):
    return host.isSuitableForVm(vm)
       and host.storage >= vm.size
       and host.availableMips >= vm.requestedMips
       and host.availableRam >= vm.requestedRam
       and host.freePes >= vm.numberOfPes

allocateHostForVm(vm, host):
    if not eligible: return false
    if host.vmCreate(vm) succeeds:
        record vm in vmTable, usedPes and placementHistory; return true
    return false
```

**Expected strengths (before experiments).** Very fast (O(number of hosts) in the worst case), simple, deterministic, and tends to pack VMs onto the earliest hosts, leaving later hosts free.

**Expected weaknesses (before experiments).** The result depends on host ordering; early hosts may become fragmented while later hosts stay completely idle, and it does not try to balance load or minimize waste.

### B. Best-Fit

**Explanation.** Every eligible host is scored according to the resources that would remain after placing the VM. The host with the smallest score (tightest fit) is chosen, so the VM goes where it wastes least capacity.

**Resource scoring formula.** For each eligible host:
```
cpuFree = (host.availableMips - vm.requestedMips) / host.totalMips
ramFree = (host.availableRamForProvisioner - vm.requestedRam) / host.totalRam
score   = (clamp(cpuFree,0,1) + clamp(ramFree,0,1)) / 2
```
CPU and RAM are combined with **equal weights (0.5 each)** after normalizing each to its host capacity. A smaller score means fewer resources remain (a tighter fit). `getAvailableMips()` is the MIPS still free on the host's PEs and `getAvailableRam()` comes from the host's `RamProvisioner`.

**Pseudocode.**
```
allocateHostForVm(vm):
    if vm is null or vm already placed: return false
    candidates = []
    for host in hostList:
        if eligible(host, vm): candidates.add((host, score(host, vm)))
    sort candidates by (score ascending, host id ascending)   // deterministic tie-break
    for (host, score) in candidates:
        if allocateHostForVm(vm, host): return true
    log "no host can accommodate VM"; return false
```
`allocateHostForVm(vm, host)` and `eligible()` are identical in structure to First-Fit; the only difference is the candidate ordering.

**Expected strengths (before experiments).** Better packing than First-Fit in principle: VMs concentrate on hosts where they fit closely, preserving large empty hosts for future large VMs.

**Expected weaknesses (before experiments).** It computes a score for every host (slower than First-Fit), and aggressive packing may overload a few hosts, which could increase contention if workloads were CPU-bound.

### C. Worst-Fit

**Explanation.** The same scoring formula as Best-Fit is used, but the host with the **largest** score (roomiest fit) is chosen, so VMs are spread onto hosts with the most remaining capacity.

**Resource scoring formula.** Identical to Best-Fit: `score = (clamp(cpuFree) + clamp(ramFree)) / 2`, with equal CPU/RAM weights. Here a larger score means more resources remain, i.e. the roomiest host.

**Pseudocode.**
```
allocateHostForVm(vm):
    if vm is null or vm already placed: return false
    candidates = []
    for host in hostList:
        if eligible(host, vm): candidates.add((host, score(host, vm)))
    sort candidates by (score descending, host id ascending)   // deterministic tie-break
    for (host, score) in candidates:
        if allocateHostForVm(vm, host): return true
    log "no host can accommodate VM"; return false
```

**Expected strengths (before experiments).** Balances VMs across hosts and keeps no single host near its capacity; useful when future VMs are unknown or when contention on one host should be avoided.

**Expected weaknesses (before experiments).** It consumes the capacity of many hosts at once, so it may leave no single host with enough free capacity for a future very large VM.

### D. Implementation

**Java class names** (all independent, all directly extend `org.cloudbus.cloudsim.VmAllocationPolicy`):

| Policy | New source file |
|---|---|
| First-Fit | `sources/org/cloudbus/cloudsim/FirstFitVmAllocationPolicy.java` |
| Best-Fit | `sources/org/cloudbus/cloudsim/BestFitVmAllocationPolicy.java` |
| Worst-Fit | `sources/org/cloudbus/cloudsim/WorstFitVmAllocationPolicy.java` |

Supporting files: `examples/org/cloudbus/cloudsim/examples/placement/PlacementPolicyDemo.java` (runs the personalized configuration with a chosen policy) and `examples/org/cloudbus/cloudsim/examples/placement/PlacementPolicySelfTest.java` (failure-path test).

**Important methods.**
- `allocateHostForVm(Vm)` — the policy-specific host-selection algorithm (ordering versus scoring).
- `allocateHostForVm(Vm, Host)` — eligibility check, `host.vmCreate(vm)`, and `vmTable`/`usedPes`/`freePes` bookkeeping shared by all three classes in shape but implemented separately in each.
- `isEligible(Host, Vm)` — `Host.isSuitableForVm()` plus explicit storage, available MIPS, available RAM and free-PE checks, so CPU/RAM cannot be over-allocated.
- `remainingResourceScore(Host, Vm)` — Best-Fit/Worst-Fit only; formula above.
- `deallocateHostForVm(Vm)` — calls `host.vmDestroy(vm)` and restores `freePes`.
- `getHost(Vm)` / `getHost(int, int)` — required by `Datacenter`.
- `getPlacementHistory()` — a permanent VM→Host record used only for reporting; the normal `vmTable` is cleared when the broker destroys VMs at the end of a run.
- `optimizeAllocation()` returns `null`: migration/re-optimization is out of scope for this task.

**Integration with CloudSim.** Each policy is passed to the `Datacenter` constructor exactly where `VmAllocationPolicySimple` was used in Task 3. `Datacenter.processVmCreate()` calls `allocateHostForVm(vm)`; all resource changes go through `Host.vmCreate()` / `Host.vmDestroy()`, so CloudSim's own provisioners remain authoritative. No existing project file was modified.

**How to execute each policy.**
```bash
JAVA_HOME=/home/neo/.vscode/extensions/redhat.java-1.58.0-linux-x64/jre/25.0.4.1-linux-x86_64
$JAVA_HOME/bin/javac -cp "jars/*" -d classes \
  sources/org/cloudbus/cloudsim/FirstFitVmAllocationPolicy.java \
  sources/org/cloudbus/cloudsim/BestFitVmAllocationPolicy.java \
  sources/org/cloudbus/cloudsim/WorstFitVmAllocationPolicy.java \
  examples/org/cloudbus/cloudsim/examples/placement/PlacementPolicyDemo.java \
  examples/org/cloudbus/cloudsim/examples/placement/PlacementPolicySelfTest.java
$JAVA_HOME/bin/java -cp "jars/*:classes" org.cloudbus.cloudsim.examples.placement.PlacementPolicyDemo first
$JAVA_HOME/bin/java -cp "jars/*:classes" org.cloudbus.cloudsim.examples.placement.PlacementPolicyDemo best
$JAVA_HOME/bin/java -cp "jars/*:classes" org.cloudbus.cloudsim.examples.placement.PlacementPolicyDemo worst
$JAVA_HOME/bin/java -cp "jars/*:classes" org.cloudbus.cloudsim.examples.placement.PlacementPolicySelfTest
```
In VS Code, open `PlacementPolicyDemo.java` and click **Run Java** to run the default (`first`); use the terminal commands above to pass `best`/`worst` as arguments.

### E. Initial Verification

All three scenarios were executed with the unchanged personalized configuration (seed 8604, 10 hosts, 20 VMs, 100 cloudlets). Each run printed the actual policy class from `datacenter.getVmAllocationPolicy()`, the per-host VM counts, capacity checks and cloudlet totals.

| Measure | First-Fit | Best-Fit | Worst-Fit |
|---|---|---|---|
| Policy class used | FirstFitVmAllocationPolicy | BestFitVmAllocationPolicy | WorstFitVmAllocationPolicy |
| VMs allocated | 20 | 20 | 20 |
| Cloudlets received | 100 | 100 | 100 |
| Cloudlets successful / failed | 100 / 0 | 100 / 0 | 100 / 0 |
| Capacity violations detected | NO | NO | NO |
| Simulation finish time (s) | 245.27 | 245.27 | 245.27 |
| Exit code | 0 | 0 | 0 |

**VMs per host (actual measured placement):**

| Host | First-Fit | Best-Fit | Worst-Fit |
|---|---|---|---|
| 0 (8 PE, 1860 MIPS) | 7 (all Small) | 5 (all Small) | 1 (Small VM 9) |
| 1 (8 PE, 1860 MIPS) | 0 | 0 | 1 (Small VM 12) |
| 2 (8 PE, 1860 MIPS) | 0 | 0 | 1 (Small VM 15) |
| 3 (8 PE, 1860 MIPS) | 0 | 0 | 1 (Small VM 18) |
| 4 (8 PE, 1860 MIPS) | 0 | 0 | 0 |
| 5 (16 PE, 2660 MIPS) | 10 | 10 | 3 |
| 6 (16 PE, 2660 MIPS) | 3 | 5 | 3 |
| 7 (16 PE, 2660 MIPS) | 0 | 0 | 3 |
| 8 (16 PE, 2660 MIPS) | 0 | 0 | 4 |
| 9 (16 PE, 2660 MIPS) | 0 | 0 | 3 |

In the First-Fit run, for example, host 0 used 12180/32768 MB RAM and 7000/14880 MIPS, and host 5 used 13050/65536 MB RAM and 22500/42560 MIPS; no host exceeded its capacity in any run.

**Determinism.** Each policy was run twice; the complete outputs were byte-for-byte identical. Tie-breaking is by ascending host id in all three policies.

**Failure path.** `PlacementPolicySelfTest` gave each policy one host with a single 1000-MIPS PE, 256 MB RAM and 100 units of storage. For all three policies, a 2500-MIPS / 512-MB VM was rejected gracefully (`false`, logged "No host can accommodate VM"), a 500-MIPS / 128-MB VM was accepted, and `deallocateHostForVm()` removed it from the host map. All self-tests passed.

**Expected versus measured.** The expected behaviours (First-Fit packing early hosts, Best-Fit tighter packing, Worst-Fit spreading) were confirmed by the measured host counts above. The measured finish time is identical (245.27 s) for all three policies; this is **not** a performance comparison and was expected, because placement does not change VM MIPS or the cloudlet→VM binding, and every host has enough CPU/RAM for the VMs assigned to it. No energy measurement, multiple seeds, CPU statistics, charts or analytical conclusion is made here — those belong to the later experimental tasks.

**Problems encountered and resolved.**
1. `Host.isSuitableForVm()` does not check storage, so an explicit `host.getStorage() >= vm.getSize()` guard was added to every policy.
2. The broker destroys all VMs at the end of a run, and `deallocateHostForVm()` empties `vmTable`; a separate `placementHistory` map was added so per-host results can still be printed after the simulation.
3. Compiling the demo needed the new policies on the classpath; compiling all new sources in one `javac` invocation (as shown above) resolved this.
4. The 1860-MIPS hosts cannot host the 2000/2500-MIPS VMs under `VmSchedulerSpaceShared`; this was handled by the eligibility checks rather than by changing the personalized configuration.

**Final state checks.** The Task 3 file `PersonalizedDatacenter8604.java` and the Task 2 file `TwoHostsFourVmsEightCloudletsSpaceShared.java` were not modified and both still run successfully (8/8 and 100/100 cloudlets respectively). This section was appended to `answer.md` without changing the Task 3 section.

---

# Part 3 — Evaluation and Comparison

## Task 5 — Experimental Evaluation

### A. Experimental Setup

**Personalized configuration (unchanged from Task 3/4).** Student number suffix **8604**; **10 hosts**, **20 VMs**, **100 cloudlets**. Hosts 0–4 have 8 PEs × 1860 MIPS and 32768 MB RAM; hosts 5–9 have 16 PEs × 2660 MIPS and 65536 MB RAM (MIPS from `Constants.HOST_MIPS`). VMs are the project's three instance types (1000/2500/2000 MIPS, 1 PE, 1740/870/1740 MB RAM, bandwidth 100000, image 2500 MB), assigned round-robin. Cloudlets have file/output size 300, 1 PE, `UtilizationModelFull`, and lengths uniformly drawn from 20000–60000 MI.

**Policies.** The three independent classes from Task 4: `FirstFitVmAllocationPolicy`, `BestFitVmAllocationPolicy`, `WorstFitVmAllocationPolicy`. Hosts are `HostDynamicWorkload` instances (instead of plain `Host`) so CloudSim records a `HostStateHistoryEntry` time series of allocated MIPS; the plain `Datacenter` and the same policies are otherwise unchanged.

**Seeds.** 8604, 8605, 8606, 8607, 8608 — five runs per policy, **15 runs total**. For a given seed, all three policies receive byte-identical VM and cloudlet lists (`new Random(seed)` with the same generation code), so only the placement decision differs.

**Fairness and state reset.** Each run calls `CloudSim.init(1, Calendar.getInstance(), false)` first; in CloudSim 3.0.3 this calls `initialize()`, which creates new entity/event-queue objects and resets the clock to 0. Every run creates fresh hosts, VMs, cloudlets, broker and datacenter objects — nothing is reused across runs. Logging is disabled during the batch (`Log.disable()`); results are written to CSV instead of parsed from console output. The harness also asserts at run time that the host count is 10, VM count 20, cloudlet count 100, that all 20 VMs were placed, that the datacenter actually holds the requested policy class, and that no host's allocated RAM or MIPS exceeds its capacity. No assertion failed in any of the 15 runs.

**How the experiments were executed:**
```bash
JAVA_HOME=/home/neo/.vscode/extensions/redhat.java-1.58.0-linux-x64/jre/25.0.4.1-linux-x86_64
$JAVA_HOME/bin/javac -cp "jars/*:classes" -d classes \
  examples/org/cloudbus/cloudsim/examples/evaluation/PolicyEvaluation.java \
  examples/org/cloudbus/cloudsim/examples/evaluation/Task5ChartGenerator.java
$JAVA_HOME/bin/java -cp "jars/*:classes" org.cloudbus.cloudsim.examples.evaluation.PolicyEvaluation
$JAVA_HOME/bin/java -cp "jars/*:classes" org.cloudbus.cloudsim.examples.evaluation.Task5ChartGenerator
```

### B. Evaluation Metrics

All statistics across hosts use the **population** standard deviation (`sqrt(sum((x−mean)^2)/n)`, n = 10 hosts); statistics across seeds use the same definition with n = 5.

- **Active Hosts** — number of hosts with at least one VM in the policy's placement record (0–10).
- **CPU Utilization (per host)** — time-weighted average allocated MIPS divided by the host's total MIPS:
  `U_h = (Σ_i A_i · Δt_i) / (MIPS_total · makespan)`, where `A_i` is `HostStateHistoryEntry.getAllocatedMips()` held constant from entry *i* to the next entry and `Δt_i` is that interval length. The last recorded state is held until the makespan; `[0, first entry]` contributes idle time. Reported as a percentage. The average and standard deviation are taken over **all 10 hosts** (inactive hosts contribute 0%).
- **Memory Utilization (per host)** — `100 × allocated RAM / total RAM`. Because VMs never migrate and RAM allocation is constant during a run, allocated RAM is taken from the policy's final placement record. Reported as a percentage; average and standard deviation over all 10 hosts.
- **Makespan (s)** — `latest cloudlet finish time − earliest cloudlet submission time`, using `Cloudlet.getFinishTime()` and `Cloudlet.getSubmissionTime()` (the latter is set by `ResCloudlet` when the cloudlet arrives at its VM, about 0.1 s in these runs).
- **Average Response Time (s)** — mean over successful cloudlets of `finish time − submission time` (not CPU execution time, which is `finish − start`).
- **Total Energy (J)** — described in section C.

### C. Energy Model

**Linear power model required by the assignment:** `P(U) = P_idle + (P_max − P_idle) × U`, with U clamped to [0,1].

**Actual project power constants.** They were not invented: they were read from the project's own SPECpower model classes via their public `getPower()` method at U = 0 and U = 1 (the first and last entries of each class's SPECpower array):

| Host type | Project class | P_idle (W) | P_max (W) |
|---|---|---|---|
| 1860 MIPS PE (hosts 0–4) | `PowerModelSpecPowerHpProLiantMl110G4Xeon3040` | 86.0 | 117.0 |
| 2660 MIPS PE (hosts 5–9) | `PowerModelSpecPowerHpProLiantMl110G5Xeon3075` | 93.7 | 135.0 |

**Integration method.** Energy is post-processed from the same `HostStateHistoryEntry` trace used for CPU utilization. Between consecutive entries the host state (and therefore power) is held constant; `E_h = Σ_i P(U_i) · Δt_i` over `[0, makespan]`. The sampling interval is therefore **event-driven, not fixed** — a new sample is produced whenever CloudSim updates cloudlet processing (`updateVmsProcessing`). Power is integrated with the rectangle method using the piecewise-constant state from each entry. Every **active** host consumes its idle power over the whole makespan, including periods with zero allocated MIPS; **inactive hosts are assumed switched off (0 W)**, which is an explicit assumption of this study. Results are in Joules (Watts × seconds).

**Assumptions/limitations of the energy calculation:** the assignment's linear model is used instead of the project's piecewise SPECpower curve; no DVFS, turbo, migration or SLA effects are modelled; host core/RAM counts were changed for the personalized scenario while the per-server power endpoints were kept; the hosts are plain `Datacenter` hosts with dynamic-workload state tracking, not `PowerDatacenter` hosts with online power accounting.

### D. Experimental Results

All 15 individual runs completed successfully: 100/100 cloudlets succeeded in every run, 0 failed. Full data is in `results/task5-runs.csv` (15 data rows) and per-host details in `results/task5-host-cpu.csv` (150 rows).

| Policy | Seed | Active Hosts | Avg CPU (%) | CPU Std (%) | Avg Mem (%) | Mem Std (%) | Makespan (s) | Avg Response (s) | Energy (J) |
|---|---|---|---|---|---|---|---|---|---|
| First-Fit | 8604 | 3 | 11.6309 | 19.8024 | 6.2393 | 11.9040 | 245.1729 | 72.6983 | 77619.8655 |
| First-Fit | 8605 | 3 | 11.6308 | 19.8021 | 6.2393 | 11.9040 | 236.4147 | 77.4837 | 74846.9320 |
| First-Fit | 8606 | 3 | 11.6309 | 19.8022 | 6.2393 | 11.9040 | 240.4479 | 77.3418 | 76123.8833 |
| First-Fit | 8607 | 3 | 11.6305 | 19.8016 | 6.2393 | 11.9040 | 223.6670 | 75.2122 | 70810.8830 |
| First-Fit | 8608 | 3 | 11.6309 | 19.8024 | 6.2393 | 11.9040 | 245.3075 | 72.7874 | 77662.4812 |
| Best-Fit | 8604 | 3 | 10.7571 | 17.0500 | 5.7083 | 9.5738 | 245.1729 | 72.6983 | 77074.3633 |
| Best-Fit | 8605 | 3 | 10.7570 | 17.0498 | 5.7083 | 9.5738 | 236.4147 | 77.4837 | 74320.9245 |
| Best-Fit | 8606 | 3 | 10.7571 | 17.0499 | 5.7083 | 9.5738 | 240.4479 | 77.3418 | 75588.8984 |
| Best-Fit | 8607 | 3 | 10.7567 | 17.0494 | 5.7083 | 9.5738 | 223.6670 | 75.2122 | 70313.2503 |
| Best-Fit | 8608 | 3 | 10.7571 | 17.0500 | 5.7083 | 9.5738 | 245.3075 | 72.7874 | 77116.6794 |
| Worst-Fit | 8604 | 9 | 10.3202 | 5.4271 | 5.4428 | 2.4800 | 245.1729 | 72.6983 | 208974.3226 |
| Worst-Fit | 8605 | 9 | 10.3201 | 5.4270 | 5.4428 | 2.4800 | 236.4147 | 77.4837 | 201509.0855 |
| Worst-Fit | 8606 | 9 | 10.3202 | 5.4270 | 5.4428 | 2.4800 | 240.4479 | 77.3418 | 204946.8689 |
| Worst-Fit | 8607 | 9 | 10.3198 | 5.4269 | 5.4428 | 2.4800 | 223.6670 | 75.2122 | 190643.3136 |
| Worst-Fit | 8608 | 9 | 10.3202 | 5.4271 | 5.4428 | 2.4800 | 245.3075 | 72.7874 | 209089.0518 |

**Mean ± standard deviation across the five seeds:**

| Policy | Active Hosts | Avg CPU Utilization (%) | CPU Std Dev (%) | Avg Memory Utilization (%) | Memory Std Dev (%) | Makespan (s) | Avg Response Time (s) | Energy (J) |
|---|---|---|---|---|---|---|---|---|
| First-Fit | 3.00 ± 0.00 | 11.6308 ± 0.0002 | 19.8021 ± 0.0003 | 6.2393 ± 0.0000 | 11.9040 ± 0.0000 | 238.20 ± 7.98 | 75.10 ± 2.09 | 75412.81 ± 2527.28 |
| Best-Fit | 3.00 ± 0.00 | 10.7570 ± 0.0002 | 17.0498 ± 0.0002 | 5.7083 ± 0.0000 | 9.5738 ± 0.0000 | 238.20 ± 7.98 | 75.10 ± 2.09 | 74882.82 ± 2509.51 |
| Worst-Fit | 9.00 ± 0.00 | 10.3201 ± 0.0002 | 5.4270 ± 0.0001 | 5.4428 ± 0.0000 | 2.4800 ± 0.0000 | 238.20 ± 7.98 | 75.10 ± 2.09 | 203032.53 ± 6803.89 |

CPU and memory utilization are nearly identical across seeds because VM placement depends only on the fixed VM sequence; makespan, response time and energy vary because cloudlet lengths change with the seed. For any given seed, makespan and response time are identical across the three policies — placement does not change VM MIPS or the cloudlet→VM binding.

### E. Charts and Interpretation

**Chart 1 — Energy Consumption Comparison**

![Average energy consumption by placement policy with standard-deviation error bars](charts/task5-energy-comparison.png)

The bars show mean energy over five seeds with error bars of ±1 population standard deviation. First-Fit (75.4 kJ) and Best-Fit (74.9 kJ) are close; Worst-Fit (203.0 kJ) consumes about 2.7× more because its nine active hosts each draw idle power for the entire makespan. The error bars (±2.5 kJ, ±2.5 kJ, ±6.8 kJ) do not overlap between Worst-Fit and the other two.

**Chart 2 — Host Load Distribution**

![Average CPU utilisation per host for the three placement policies](charts/task5-host-cpu-distribution.png)

The grouped bars show the mean CPU utilization per host over five seeds. First-Fit concentrates load on hosts 0, 5 and 6 (peaks around 47% and 53%); Best-Fit also uses three hosts but with a slightly lower peak (~47% on host 5); Worst-Fit spreads load over nine hosts at roughly 7–18% each. This visualizes the trade-off between consolidation and even distribution.

### F. Discussion

Based on the measured results above:

- **Fewest Active Hosts:** First-Fit and Best-Fit tie at **3 active hosts** each; Worst-Fit uses **9**.
- **Most even CPU load distribution:** **Worst-Fit**, with the lowest across-host CPU standard deviation (**5.43%**, versus 17.05% for Best-Fit and 19.80% for First-Fit). Its per-host bars in Chart 2 are visibly the flattest.
- **Least energy:** **Best-Fit**, **74,882.82 J** mean, about 0.7% below First-Fit (75,412.81 J) and about 63% below Worst-Fit (203,032.53 J). The First/Best difference is small because both consolidate onto the same three hosts.
- **Lowest response time:** **all three are equal** — 75.10 s mean (identical per seed). Makespan is likewise identical at 238.20 s mean. Placement did not affect execution times in this configuration because every host assigned a VM had sufficient PE capacity and no contention occurred.
- **Trade-offs:** consolidation (First/Best-Fit) saves energy by keeping seven hosts switched off, but produces uneven CPU load (high standard deviation) and hotter spots on a few hosts; spreading (Worst-Fit) balances load and leaves more headroom per host, but pays a large idle-power penalty. In this particular workload there is **no measured performance cost** for consolidation, so Best-Fit is the best overall policy here; this conclusion is limited to the tested configuration and would need re-checking with contended workloads.

### G. Limitations

1. The energy model is a post-processed linear fit to the endpoints of the project's SPECpower models; it is not the full SPECpower curve and ignores DVFS, turbo and temperature effects.
2. CPU utilization samples are event-driven rather than taken at a fixed interval; the state between events is assumed constant, and the tail after the last event is held until the makespan.
3. Memory utilization is derived from the static placement because this CloudSim configuration has no migration and constant RAM demand; it is not a time-varying measurement.
4. Only one workload type (`UtilizationModelFull`), one hardware/VM configuration and five seeds were tested; no significance tests were performed, so small differences such as First-Fit versus Best-Fit energy should not be over-interpreted.
5. Inactive hosts are assumed powered off (0 W). If they were left idle instead, Worst-Fit's energy would be even higher relative to the consolidated policies.
6. The experiments do not include PowerDatacenter migrations, SLAs, First/Best/Worst-Fit tuning, or the analytical questions of Part 4.

**Reliability checks.** All 15 runs completed (exit code 0), each with exactly 10 hosts, 20 VMs and 100 cloudlets; 100/100 cloudlets succeeded in every run; the requested policy class was verified inside the datacenter at run time; no host exceeded its CPU or RAM capacity; `CloudSim.init()` reset the simulation state before each run. The Task 2, Task 3 and Task 4 examples remain unchanged and functional, and all earlier sections of `answer.md` were preserved.

---

# Part 4 — Analytical Questions

The answers below use the actual measurements from Task 5 (`results/task5-runs.csv`) and the additional 40-VM experiment (`results/task6-double-vms.csv`). Statements are labelled as **measured**, **prediction**, **theoretical explanation** or **assumption** where the distinction matters.

## Question 1 — Energy Consumption vs Response Time

**Measured.** Best-Fit consumed the least energy in the original 20-VM experiment: **74,882.82 ± 2,509.51 J**, versus **75,412.81 ± 2,527.28 J** for First-Fit and **203,032.53 ± 6,803.89 J** for Worst-Fit. Makespan (**238.20 ± 7.98 s**) and average response time (**75.10 ± 2.09 s**) were **identical for all three policies**, for every individual seed.

**Theoretical explanation of the energy ranking.** Both First-Fit and Best-Fit activated only **3 hosts**, while Worst-Fit activated **9**. Under the linear model `P = P_idle + (P_max − P_idle)·U`, every active host pays its idle power (86 W for the 1860-MIPS hosts, 93.7 W for the 2660-MIPS hosts) continuously over the whole makespan. Worst-Fit therefore pays six extra idle power draws for about 238 s, which explains roughly 2.7× the energy. Between the two consolidating policies, Best-Fit's placement produced slightly lower average CPU utilization on the active hosts (10.76% versus 11.63%); because power grows linearly with utilization, its integrated energy is marginally lower.

**Response time.** Placement does not change a cloudlet's VM MIPS or its cloudlet→VM binding, and no host in these runs lacked CPU capacity, so every cloudlet executed for the same duration under every policy. Response time is `finish − submission`, not CPU execution time; since submission and execution times were identical across policies, the measured response times were identical. We therefore do **not** claim that any policy had better execution performance — the measured performance was the same.

**Is the First/Best difference meaningful?** The gap is **529.99 J on average (0.71%)**, while the across-seed standard deviation of each policy is about **2,510–2,527 J (≈3.3%)**. Because both policies were run with the same five seeds, the paired per-seed differences are small but consistent (497.63–545.80 J), which reflects a deterministic placement difference rather than random noise. However, no formal significance test was performed, n = 5 is small, and the effect is below 1%; we conclude that the difference is **not practically meaningful** and should not be used to claim Best-Fit outperforms First-Fit in performance or energy in a general sense.

**Trade-off.** Consolidation (First/Best-Fit) minimizes energy by keeping hosts switched off, but concentrates load and gives a higher across-host CPU standard deviation (19.80% and 17.05% versus 5.43% for Worst-Fit). Spreading (Worst-Fit) balances load and leaves per-host headroom, but multiplies idle-power cost. In this particular workload there was **no measured response-time penalty** for consolidation, but a contended real workload could reverse that result.

## Question 2 — Doubling the Number of VMs

**Prediction before running.** With 40 one-PE VMs and 10 hosts providing 120 PEs and large RAM headroom, all VMs should be allocated; Worst-Fit should still activate the most hosts and consume the most energy, while First/Best-Fit should remain close. Because 100 cloudlets would be spread over twice as many VMs, each VM would run fewer cloudlets, so makespan and response time should **decrease** even though more hosts are active.

**Additional experiment.** A separate class, `examples/org/cloudbus/cloudsim/examples/evaluation/DoubleVmExperiment.java`, repeated the exact Task 5 configuration with the **only** change `NUM_VMS = 40`. Hosts, VM type definitions, cloudlet generation (`new Random(8604)`, 20000–60000 MI, file/output 300, 1 PE, `UtilizationModelFull`), policies, metrics, power constants and integration method are unchanged. The cloudlet→VM rule is again `i % NUM_VMS`, so VMs 0–19 receive 3 cloudlets and VMs 20–39 receive 2. Results: `results/task6-double-vms.csv` and `results/task6-double-vms-host.csv`.

**Measured results (seed 8604, 3 runs):**

| Policy | VMs allocated | Active Hosts | Avg CPU (%) | Avg Memory (%) | CPU Std (%) | Makespan (s) | Avg Response (s) | Energy (J) | Cloudlets OK |
|---|---|---|---|---|---|---|---|---|---|
| First-Fit | 40 / 40 | 5 | 23.1371 | 12.6114 | 23.9644 | 137.8909 | 44.2698 | 74,319.3945 | 100 / 100 |
| Best-Fit | 40 / 40 | 5 | 20.5165 | 11.0184 | 23.9012 | 137.8909 | 44.2698 | 74,461.0376 | 100 / 100 |
| Worst-Fit | 40 / 40 | 10 | 21.8268 | 11.8149 | 7.3715 | 137.8909 | 44.2698 | 135,275.9430 | 100 / 100 |

No VM failed to be allocated and no host exceeded its CPU or RAM capacity; all 100 cloudlets succeeded in all three runs.

**Comparison with the 20-VM results:**

| Metric (mean over policies/seeds) | 20 VMs (Task 5) | 40 VMs (Task 6) |
|---|---|---|
| Active hosts, First/Best/Worst | 3 / 3 / 9 | 5 / 5 / 10 |
| Makespan (s) | 238.20 | 137.89 |
| Avg response time (s) | 75.10 | 44.27 |
| Energy, First/Best/Worst (J) | 75,412.81 / 74,882.82 / 203,032.53 | 74,319.39 / 74,461.04 / 135,275.94 |
| Avg CPU, First/Best/Worst (%) | 11.63 / 10.76 / 10.32 | 23.14 / 20.52 / 21.83 |
| Avg memory, First/Best/Worst (%) | 6.24 / 5.71 / 5.44 | 12.61 / 11.02 / 11.81 |

**Discussion.**
- **All 40 VMs were allocated** by every policy; the prediction was correct because 10 hosts offer far more PEs and RAM than 40 VMs require.
- **The ranking partly changed.** Worst-Fit is still by far the largest energy consumer, but **First-Fit (74,319.39 J) now beats Best-Fit (74,461.04 J)** by 141.65 J (0.19%) — a reversal of the tiny Task 5 gap. The per-host CSV shows why: Best-Fit placed 2 VMs on host 8, activating an additional nearly empty 2660-MIPS host and paying its idle power, while First-Fit packed those VMs onto already active hosts (host 7 ended with 6 VMs). This is a concrete example of a greedy heuristic making a locally reasonable but globally worse choice.
- **Energy decreased overall** despite doubling VMs: makespan fell from 238.20 s to 137.89 s because cloudlets were spread over twice as many VMs. Average power actually rose (e.g. First-Fit 316.6 W → 538.9 W; Worst-Fit 852.4 W → 981.2 W), so the reduction is a duration effect, not improved power efficiency per unit time.
- **Fragmentation became more significant.** First/Best-Fit needed 5 active hosts instead of 3 and Worst-Fit used all 10. The 1860-MIPS hosts can only accept 1000-MIPS Small VMs under `VmSchedulerSpaceShared`, so 14 Small VMs now fill roughly two 8-PE hosts, while Medium/Large VMs must go to the 2660-MIPS hosts. Best-Fit's 2-VM placement on host 8 shows fragmentation directly.
- **Assumption:** conclusions are for this single seed and fixed VM sequence; no five-seed statistical study was repeated for 40 VMs.

## Question 3 — Bin Packing Problem

**Relationship.** VM placement is a (multi-dimensional/vector) bin-packing problem: hosts are bins with capacities (CPU MIPS, PEs, RAM, bandwidth, storage), and VMs are items carrying a demand vector for each resource. The aim is to pack all items into as few bins as possible (minimizing active hosts and idle power) or to balance load, subject to every dimension's capacity constraint.

**Why optimal placement is difficult.** Even one-dimensional bin packing is NP-hard, and deciding whether a given packing exists is NP-complete; the search space grows combinatorially with the number of hosts and VMs. Heterogeneous host sizes and multiple simultaneous resource dimensions make it vector bin packing, which is harder still: a VM that fits in CPU may not fit in RAM, and a placement that is best now may block a large VM later. An exact solution would require global search or integer programming, which is too slow for online placement in a datacenter.

**Why the implemented policies are heuristics.** First-Fit, Best-Fit and Worst-Fit make greedy, local, one-at-a-time decisions using only the current host state; they never reconsider earlier placements and have no global optimality guarantee. Their deterministic tie-breaking makes them reproducible, not optimal. Best/Worst-Fit use the same normalized CPU/RAM score, differing only in whether they minimize or maximize remaining capacity.

**Connection to actual Task 5/6 placements.** Worst-Fit's "roomiest host" rule spread VMs over **9 hosts (20 VMs)** and **10 hosts (40 VMs)**, producing the most even CPU load (standard deviation 5.43% and 7.37%) but the highest energy. First/Best-Fit packed into **3 hosts** and then **5 hosts**, achieving lower energy but higher imbalance. In the 40-VM run, Best-Fit's choice to activate host 8 with only 2 VMs made it slightly worse than First-Fit — empirical confirmation that a greedy heuristic can be locally sensible yet globally suboptimal.

## Question 4 — CloudSim Limitations

**What CloudSim does model (actual capability).** It models discrete-event scheduling of cloudlets, CPU MIPS allocation through VM/host schedulers, RAM/bandwidth/storage provisioners, VM creation/destruction, utilization histories, network topologies (in the separate network package) and power models. Our implementation uses plain `Datacenter` hosts with `HostDynamicWorkload` state history and post-processes energy; it does not use `PowerDatacenter` migrations or DVFS.

- **Virtualization isolation overhead.** CloudSim treats a VM as a software object that receives an exact MIPS share; there is no hypervisor scheduling cost, no VM-exit/context-switch cost and no memory-translation overhead. **Prediction:** on real hardware, effective MIPS would be slightly lower, making makespan and response time longer and energy higher, especially when many VMs share a host — this could weaken the apparent advantage of consolidation.
- **Noisy Neighbor effects.** Co-located VMs in CloudSim get deterministic shares with no cache, memory-bandwidth, disk or I/O contention; `VmSchedulerSpaceShared` gives whole PEs, and time-shared schedulers divide MIPS evenly. **Prediction:** real co-location introduces variance, so First/Best-Fit's concentrated hosts could suffer performance degradation while Worst-Fit's spread might gain a relative advantage that our results do not show.
- **VM boot delays.** A VM is created at t = 0.1 simulation seconds with no boot sequence. **Prediction:** real VMs need seconds to minutes to boot, adding startup latency and energy; this would matter more for policies and workloads that create many short-lived VMs.
- **Real-world failures.** CloudSim has no hardware, network or power failures in our scenario, no retries and no failure-driven migration. **Prediction:** real failures would add downtime and recovery cost; spreading VMs across hosts (Worst-Fit) could be more fault-tolerant than packing them onto three hosts, reversing the energy-based preference.

**Effect on our conclusions.** The measured energy ranking is valid *within* this simulated model, but the unmodelled overheads and failures could change it in practice. Most importantly, the identical response times across policies are a consequence of the idealized contention-free model; with real isolation overhead or noisy neighbors, placement would likely affect performance. These are limitations of the simulation framework **and** of our particular implementation (no migration, no DVFS, static energy post-processing, inactive hosts assumed off), not bugs in the measured CSV data.

## Question 5 — Virtual Machines vs Containers

Hardware virtualization runs each VM on a hypervisor with its own guest operating system and strong kernel-level isolation, but it pays higher CPU, memory and storage overhead; containers share the host kernel (with namespace/cgroup isolation) and are lighter, starting faster with less resource overhead. VMs are typical for untrusted multi-tenant workloads and heterogeneous operating systems, while containers suit trusted, fast-scaling application microservices and CI/CD pipelines.
