# MVP Simulation Acceptance Scenarios

These scenarios provide manually reasoned expected results for Macroscape simulation contract `1.0.0`.

They will later become automated acceptance tests. Their purpose is to test behaviour, not only individual methods.

## Scenario 1 - No capacity pressure

### Input

```text
Traffic:             1 RPS for 2 seconds
Timeout:             1,000 ms
Load-balancer delay: 10 ms
Service:             1 slot, 20 ms, queue 0
Database:            1 slot, 30 ms, queue 0
```

### Timeline

```text
Request 0:
arrival 0 ms
→ load balancer 0–10 ms
→ service 10–30 ms
→ database 30–60 ms
→ success at 60 ms

Request 1:
arrival 1,000 ms
→ load balancer 1,000–1,010 ms
→ service 1,010–1,030 ms
→ database 1,030–1,060 ms
→ success at 1,060 ms
```

### Expected result

| Metric | Expected |
|---|---:|
| Total requests | 2 |
| Successful | 2 |
| Dropped | 0 |
| Timed out | 0 |
| Simulation end | 2,000 ms |
| Successful latency | 60 ms for both |
| Successful throughput | 1.000000 RPS |
| Service busy time | 40 ms |
| Service utilization | 0.020000 |
| Database busy time | 60 ms |
| Database utilization | 0.030000 |
| Bottleneck | `NONE` |
| Reason | `NO_CAPACITY_PRESSURE` |

Neither constrained component produces waiting or dropping.

## Scenario 2 - Service queue bottleneck

### Input

```text
Traffic:             3 RPS for 1 second
Timeout:             3,000 ms
Load-balancer delay: 0 ms
Service:             1 slot, 500 ms, queue 2
Database:            1 slot, 0 ms, queue 0
```

### Arrivals

| Request | Arrival |
|---|---:|
| Request 0 | 0 ns |
| Request 1 | 333,333,333 ns |
| Request 2 | 666,666,666 ns |

### Service schedule

| Request | Processing |
|---|---:|
| Request 0 | 0–500 ms |
| Request 1 | 500–1,000 ms |
| Request 2 | 1,000–1,500 ms |

### Queue waits

| Request | Queue wait |
|---|---:|
| Request 1 | 166,666,667 ns |
| Request 2 | 333,333,334 ns |
| Total | 500,000,001 ns |
| Average | 250,000,000.500000 ns |

### Successful latencies

```text
Request 0: 500,000,000 ns
Request 1: 666,666,667 ns
Request 2: 833,333,334 ns
```

### Expected result

| Metric | Expected |
|---|---:|
| Successful | 3 |
| Dropped | 0 |
| Timed out | 0 |
| Simulation end | 1,500 ms |
| Average latency | 666,666,667.000000 ns |
| P50 latency | 666,666,667 ns |
| P95 latency | 833,333,334 ns |
| P99 latency | 833,333,334 ns |
| Successful throughput | 2.000000 RPS |
| Service utilization | 1.000000 |
| First service pressure | 333,333,333 ns |
| Bottleneck | `SERVICE` |
| Reason | `ONLY_CANDIDATE` |

## Scenario 3 - Database drops without a queue

### Input

```text
Traffic:             4 RPS for 1 second
Timeout:             3,000 ms
Load-balancer delay: 0 ms
Service:             1 slot, 0 ms, queue 0
Database:            1 slot, 600 ms, queue 0
```

### Timeline

```text
Request 0:
database 0–600 ms
→ SUCCESS

Request 1:
reaches database at 250 ms while occupied
→ DROPPED

Request 2:
reaches database at 500 ms while occupied
→ DROPPED

Request 3:
database 750–1,350 ms
→ SUCCESS
```

### Expected result

| Metric | Expected |
|---|---:|
| Successful | 2 |
| Dropped | 2 |
| Timed out | 0 |
| Drop rate | 0.500000 |
| Simulation end | 1,350 ms |
| Successful throughput | 1.481481 RPS |
| Successful latency | 600 ms for both |
| Database busy time | 1,200 ms |
| Database utilization | 0.888889 |
| Database queue entries | 0 |
| Database first queue growth | `null` |
| First database pressure | 250 ms |
| Bottleneck | `DATABASE` |
| Reason | `ONLY_CANDIDATE` |

This confirms that a direct drop counts as capacity pressure when queue capacity is zero.

## Scenario 4 - Queue and processing timeouts

### Input

```text
Traffic:             2 RPS for 1 second
Timeout:             700 ms
Load-balancer delay: 0 ms
Service:             1 slot, 1,500 ms, queue 1
Database:            1 slot, 0 ms, queue 0
```

### Timeline

```text
Request 0:
arrival 0 ms
→ starts service immediately
→ client times out during processing at 700 ms
→ server work continues until 1,500 ms
→ service slot released at 1,500 ms

Request 1:
arrival 500 ms
→ enters service queue
→ times out in the queue at 1,200 ms
→ removed from queue
→ never starts processing
```

### Expected result

| Metric | Expected |
|---|---:|
| Successful | 0 |
| Dropped | 0 |
| Timed out | 2 |
| Service-processing timeouts | 1 |
| Service-queue timeouts | 1 |
| Simulation end | 1,500 ms |
| Latency sample count | 0 |
| All latency values | `null` |
| Request 1 queue wait | 700 ms |
| Service busy time | 1,500 ms |
| Service utilization | 1.000000 |
| Bottleneck | `SERVICE` |
| Reason | `ONLY_CANDIDATE` |

This confirms that timed-out active work continues to occupy its server slot.

## Scenario 5 - Completion exactly at the deadline

### Input

```text
Traffic:             2 RPS for 1 second
Timeout:             1,000 ms
Load-balancer delay: 0 ms
Service:             1 slot, 500 ms, queue 0
Database:            1 slot, 500 ms, queue 1
```

### Timeline

```text
Request 0:
arrival 0 ms
→ service 0–500 ms
→ database 500–1,000 ms
→ success exactly at its 1,000 ms deadline

Request 1:
arrival 500 ms
→ service 500–1,000 ms
→ database 1,000–1,500 ms
→ success exactly at its 1,500 ms deadline
```

At `1,000 ms`, deterministic ordering produces:

1. Request 0 completes database processing.
2. The database slot is released.
3. Request 1 completes service processing.
4. Request 1 starts database processing.
5. Request 0’s timeout event is ignored because it already succeeded.

### Expected result

| Metric | Expected |
|---|---:|
| Successful | 2 |
| Dropped | 0 |
| Timed out | 0 |
| Latency | 1,000 ms for both |
| Simulation end | 1,500 ms |
| Successful throughput | 1.333333 RPS |
| Service utilization | 0.666667 |
| Database utilization | 0.666667 |
| Service queue entries | 0 |
| Database queue entries | 0 |
| Bottleneck | `NONE` |
| Reason | `NO_CAPACITY_PRESSURE` |

This scenario confirms both completion-at-deadline semantics and deterministic same-time event ordering.

## Acceptance gate

An MVP engine implementation satisfies this document only when all five scenarios pass with the exact terminal outcomes and rounded metrics specified here.
