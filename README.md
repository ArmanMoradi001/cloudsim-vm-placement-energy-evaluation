# CloudSim VM Placement & Energy Evaluation

Implementation and evaluation of First-Fit, Best-Fit, and Worst-Fit VM allocation policies in CloudSim, including energy consumption analysis and performance experiments.

## Overview

This repository contains a university project built on the CloudSim toolkit. It models a personalized heterogeneous datacenter, implements three independent VM placement policies, and evaluates them with multi-seed simulations. The work is organized into four parts:

1. **Part 1 — Basic modeling:** personalized datacenter (student-number suffix **8604**) and a SpaceShared scheduling experiment.
2. **Part 2 — VM placement policies:** First-Fit, Best-Fit, and Worst-Fit implementations.
3. **Part 3 — Evaluation:** 15 runs (3 policies × 5 seeds) with energy, utilization, makespan and response-time metrics, plus charts.
4. **Part 4 — Analytical questions:** energy/response-time trade-off, a 40-VM scalability experiment, bin-packing discussion, CloudSim limitations, and VMs vs containers.

Full technical documentation and all answers are in [`answer.md`](answer.md). The Persian-language report is in [`reports/`](reports/).

## Objectives

- Model a datacenter with **10 heterogeneous hosts**, **20 VMs** and **100 cloudlets** using parameters derived from student number `...8604`.
- Compare three greedy placement policies under identical workloads and seeds.
- Quantify energy consumption with the assignment's linear power model using power constants from the project.
- Verify reproducibility, capacity safety and correct policy usage for every experiment.

## Technologies used

- **Java** (source/target 1.6 in the supplied build files; compiled here with JDK 25 from the VS Code Java extension).
- **CloudSim 3.0.3** source distribution — the engine constant is `CLOUDSIM_VERSION_STRING = "3.0"`; the jars are named `cloudsim-3.0.3`.
- **Apache Commons Math 3.0** (`commons-math3-3.0.jar`) — required by the toolkit's power/statistics utilities.
- **Ant** (`build.xml`) and **Maven** (`pom.xml`) build files from the original distribution.
- Chart generation uses only the JDK (`BufferedImage`/`ImageIO`); no plotting library is required.

## Project structure

```text
sources/org/cloudbus/cloudsim/                 CloudSim 3.0.3 toolkit sources
  FirstFitVmAllocationPolicy.java               Task 4 policy A
  BestFitVmAllocationPolicy.java                Task 4 policy B
  WorstFitVmAllocationPolicy.java               Task 4 policy C
  power/Constants.java                          Original VM/host/power constants
  power/models/PowerModelSpecPower*.java        Source of P_idle / P_max values
examples/org/cloudbus/cloudsim/examples/
  PersonalizedDatacenter8604.java               Task 3 personalized scenario
  TwoHostsFourVmsEightCloudletsSpaceShared.java Task 2 SpaceShared scenario
  placement/PlacementPolicyDemo.java            Task 4 policy demo
  placement/PlacementPolicySelfTest.java        Task 4 failure-path test
  evaluation/PolicyEvaluation.java              Task 5 15-run harness
  evaluation/Task5ChartGenerator.java           Task 5 chart renderer
  evaluation/DoubleVmExperiment.java            Task 6 40-VM experiment
results/                                        CSV outputs (all experiments)
charts/                                         Generated PNG charts
reports/                                        Persian project report (DOCX)
answer.md                                       Full English documentation
build.xml, pom.xml, license.txt, readme.txt, changelog.txt, release_notes.txt
```

The upstream `docs/` Javadoc, `examples/workload/` PlanetLab traces, prebuilt `jars/`, and compiled `classes/` are intentionally not tracked (see [.gitignore](.gitignore)).

## Implemented VM allocation policies

All three classes extend `org.cloudbus.cloudsim.VmAllocationPolicy` directly and route all placement through `Host.vmCreate()`, so CloudSim's own RAM/bandwidth/PE/storage checks remain authoritative.

| Policy | Selection rule |
|---|---|
| **First-Fit** | Iterate hosts in their existing order; choose the first eligible host. |
| **Best-Fit** | Score all eligible hosts and choose the smallest score (tightest fit). |
| **Worst-Fit** | Score all eligible hosts and choose the largest score (roomiest fit). |

Best-Fit and Worst-Fit use the same normalized score, with equal CPU/RAM weights:

```text
cpuFree = (availableMips - requestedMips) / totalMips
ramFree = (availableRam - requestedRam) / totalRam
score   = (clamp(cpuFree,0,1) + clamp(ramFree,0,1)) / 2
```

Ties are broken by ascending host ID, making every policy deterministic. If no host qualifies, the policy logs the failure and returns `false`.

## Datacenter configuration

Derived from student number suffix **8604** (`8604 mod 6 = 0`, `mod 3 = 0`, `mod 4 = 0`): **10 hosts**, `10 × (2 + 0) = 20` VMs, `20 × (5 + 0) = 100` cloudlets.

- **Hosts:** 5 × (8 PEs, 32 GB RAM, 1860 MIPS/PE) and 5 × (16 PEs, 64 GB RAM, 2660 MIPS/PE); bandwidth 1,000,000; storage 1,000,000; `VmSchedulerSpaceShared`.
- **VMs:** exact project types from `power/Constants.java` — Small 1000 MIPS/1 PE/1740 MB, Medium 2500/1/870, Large 2000/1/1740; bandwidth 100,000; image 2,500 MB; `CloudletSchedulerSpaceShared`.
- **Cloudlets:** 100 tasks of 20,000–60,000 MI from `new Random(seed)`, 1 PE, file/output size 300, `UtilizationModelFull`; cloudlet `i` is bound to VM `i % VM_COUNT`.

## Experiment configuration

- **Task 5:** seeds `8604, 8605, 8606, 8607, 8608` × 3 policies = **15 runs**, 10 hosts / 20 VMs / 100 cloudlets per run.
- **Task 6:** one additional run per policy with the only change `VMs = 40`, seed `8604`, 100 cloudlets.
- Simulation state is reset with `CloudSim.init()` before each run; hosts, VMs, cloudlets and broker are newly created each time.

## Evaluation metrics

- **Active hosts** — hosts with at least one allocated VM.
- **CPU utilization** — time-weighted allocated MIPS from `HostStateHistoryEntry` divided by total host MIPS, averaged over all 10 hosts; standard deviation across hosts uses the population formula.
- **Memory utilization** — allocated RAM / total RAM × 100, from the final placement (VMs do not migrate).
- **Makespan** — latest cloudlet finish time minus earliest `Cloudlet.getSubmissionTime()`.
- **Average response time** — mean of `finish − submission` over successful cloudlets (not CPU execution time).
- **Energy** — see below.

## Energy model and assumptions

Linear model: `P(U) = P_idle + (P_max − P_idle) × U`, with `U` clamped to [0, 1]. Values are read from the project's own SPECpower model classes at `getPower(0)` and `getPower(1)`:

| Host | Project class | P_idle | P_max |
|---|---|---|---|
| 1860 MIPS | `PowerModelSpecPowerHpProLiantMl110G4Xeon3040` | 86.0 W | 117.0 W |
| 2660 MIPS | `PowerModelSpecPowerHpProLiantMl110G5Xeon3075` | 93.7 W | 135.0 W |

Power is integrated with the rectangle method over event-driven `HostStateHistoryEntry` intervals across `[0, makespan]`. Every **active** host consumes idle power for the whole period; **inactive hosts are assumed powered off (0 W)**. The model is post-processed, not `PowerDatacenter`'s online accounting; no DVFS, turbo or migration is modelled.

## Experimental results

Mean ± population standard deviation across five seeds (Task 5):

| Policy | Active Hosts | Avg CPU (%) | CPU Std (%) | Avg Memory (%) | Memory Std (%) | Makespan (s) | Avg Response (s) | Energy (J) |
|---|---|---|---|---|---|---|---|---|
| First-Fit | 3.00 ± 0.00 | 11.63 ± 0.00 | 19.80 | 6.24 | 11.90 | 238.20 ± 7.98 | 75.10 ± 2.09 | 75,412.81 ± 2,527.28 |
| Best-Fit | 3.00 ± 0.00 | 10.76 ± 0.00 | 17.05 | 5.71 | 9.57 | 238.20 ± 7.98 | 75.10 ± 2.09 | **74,882.82 ± 2,509.51** |
| Worst-Fit | 9.00 ± 0.00 | 10.32 ± 0.00 | **5.43** | 5.44 | 2.48 | 238.20 ± 7.98 | 75.10 ± 2.09 | 203,032.53 ± 6,803.89 |

40-VM scalability experiment (seed 8604, Task 6):

| Policy | VMs allocated | Active Hosts | Avg CPU (%) | Makespan (s) | Avg Response (s) | Energy (J) |
|---|---|---|---|---|---|---|
| First-Fit | 40 / 40 | 5 | 23.14 | 137.89 | 44.27 | **74,319.39** |
| Best-Fit | 40 / 40 | 5 | 20.52 | 137.89 | 44.27 | 74,461.04 |
| Worst-Fit | 40 / 40 | 10 | 21.83 | 137.89 | 44.27 | 135,275.94 |

All 100 cloudlets succeeded in every run. Best-Fit had the lowest 20-VM energy; with 40 VMs First-Fit became marginally better because Best-Fit activated a nearly empty host. Response times were identical across policies in both experiments — placement did not change VM MIPS or the cloudlet→VM binding.

Charts: [energy comparison](charts/task5-energy-comparison.png) · [host CPU distribution](charts/task5-host-cpu-distribution.png). Raw data: [`results/`](results/).

## Compile and run

The repository intentionally tracks source only. Before compiling, place these JARs in `jars/` (from the original CloudSim 3.0.3 distribution and Apache Commons Math 3.0): `cloudsim-3.0.3.jar`, `cloudsim-examples-3.0.3.jar`, `commons-math3-3.0.jar`.

```bash
export JAVA_HOME=/path/to/jdk
mkdir -p classes

$JAVA_HOME/bin/javac -cp "jars/*" -d classes \
  sources/org/cloudbus/cloudsim/{FirstFit,BestFit,WorstFit}VmAllocationPolicy.java \
  examples/org/cloudbus/cloudsim/examples/PersonalizedDatacenter8604.java \
  examples/org/cloudbus/cloudsim/examples/TwoHostsFourVmsEightCloudletsSpaceShared.java \
  examples/org/cloudbus/cloudsim/examples/placement/*.java \
  examples/org/cloudbus/cloudsim/examples/evaluation/*.java
```

Run the scenarios:

```bash
CP="jars/*:classes"

# Task 2 and Task 3
$JAVA_HOME/bin/java -cp "$CP" org.cloudbus.cloudsim.examples.TwoHostsFourVmsEightCloudletsSpaceShared
$JAVA_HOME/bin/java -cp "$CP" org.cloudbus.cloudsim.examples.PersonalizedDatacenter8604

# Task 4: policy demo and validation
for p in first best worst; do
  $JAVA_HOME/bin/java -cp "$CP" org.cloudbus.cloudsim.examples.placement.PlacementPolicyDemo "$p"
done
$JAVA_HOME/bin/java -cp "$CP" org.cloudbus.cloudsim.examples.placement.PlacementPolicySelfTest
```

The original toolkit can also be rebuilt with `ant` or `mvn package` using the supplied `build.xml` / `pom.xml` (Apache Commons Math must be on the classpath).

## Reproduce the experiments

```bash
# Task 5: 15 runs -> results/task5-runs.csv, results/task5-host-cpu.csv
$JAVA_HOME/bin/java -cp "$CP" org.cloudbus.cloudsim.examples.evaluation.PolicyEvaluation

# Task 5: charts -> charts/*.png (generated from the CSVs)
$JAVA_HOME/bin/java -cp "$CP" org.cloudbus.cloudsim.examples.evaluation.Task5ChartGenerator

# Task 6: 40-VM experiment -> results/task6-double-vms*.csv
$JAVA_HOME/bin/java -cp "$CP" org.cloudbus.cloudsim.examples.evaluation.DoubleVmExperiment
```

Repeated runs with the same seeds produce byte-identical CSV files.

## Limitations

- CPU samples are event-driven, not fixed-interval; the state between samples is held constant.
- Energy uses the linear endpoint model rather than the full SPECpower curve; inactive hosts are assumed off.
- Memory utilization is static because the scenario has no migrations.
- Only one workload type (`UtilizationModelFull`) and five seeds were used; the 0.7% Best-Fit/First-Fit energy gap is not practically meaningful.
- CloudSim does not model hypervisor isolation overhead, noisy-neighbor effects, VM boot delays or real-world failures; see Part 4 of `answer.md`.

## Author

**Arman Moradi** — student number 1404019358604 (personalization suffix 8604).
