# Macroscape MVP Simulation Contract v1.0

## Status

- Contract version: `1.0.0`
- Approved: 2026-07-26
- Product: Macroscape
- Repository: https://github.com/Bhimesh1/macroscape
- Implementation status: No simulation engine code has been written.

This document freezes the behaviour of the first Macroscape simulation engine. Implementations must follow this contract unless a later contract version explicitly changes it.

## Purpose

Macroscape is a deterministic architecture simulator for exploring system capacity, request flow, latency, and bottlenecks before implementation.

It is an early-stage architecture estimation and learning tool based on explicit assumptions. It is not a replacement for production load testing.

## MVP scope

The MVP simulates exactly one synchronous request path:

```text
CLIENT → LOAD_BALANCER → SERVICE → DATABASE
```

The engine uses deterministic discrete-event simulation with an integer nanosecond clock.

The MVP does not include:

- Random traffic or burst distributions
- Retries
- Caching
- Queues between arbitrary components
- Asynchronous messaging
- Multiple downstream services
- Per-instance service routing
- Load-balancer contention
- Server-side cancellation
- Network failures
- AI-generated bottleneck explanations

## Input contract

The engine receives one `SimulationInput` containing exactly four objects:

```json
{
  "traffic": {
    "requestsPerSecond": 1,
    "durationSeconds": 2,
    "requestTimeoutMillis": 1000
  },
  "loadBalancer": {
    "processingLatencyMillis": 10
  },
  "service": {
    "instanceCount": 1,
    "processingTimeMillis": 20,
    "concurrencyPerInstance": 1,
    "queueCapacity": 0
  },
  "database": {
    "queryProcessingTimeMillis": 30,
    "maxConcurrentQueries": 1,
    "queueCapacity": 0
  }
}
```

`CLIENT` is implicit and is not configurable.

### Field definitions

| Field | Type | Unit | Inclusive range |
|---|---|---|---:|
| `traffic.requestsPerSecond` | integer | requests/second | 1–100,000 |
| `traffic.durationSeconds` | integer | seconds | 1–3,600 |
| `traffic.requestTimeoutMillis` | long | milliseconds | 1–3,600,000 |
| `loadBalancer.processingLatencyMillis` | long | milliseconds/request | 0–600,000 |
| `service.instanceCount` | integer | instances | 1–10,000 |
| `service.processingTimeMillis` | long | milliseconds/request | 0–600,000 |
| `service.concurrencyPerInstance` | integer | concurrent requests/instance | 1–10,000 |
| `service.queueCapacity` | integer | waiting requests | 0–1,000,000 |
| `database.queryProcessingTimeMillis` | long | milliseconds/query | 0–600,000 |
| `database.maxConcurrentQueries` | integer | concurrent queries | 1–100,000 |
| `database.queueCapacity` | integer | waiting requests | 0–1,000,000 |

### Structural validation

- All four objects are required.
- Every listed field is required.
- `null` values are rejected.
- Unknown fields are rejected by the API.
- Negative processing times are invalid.
- A processing time of `0 ms` is valid.
- Version fields are not accepted as user-editable input.

### Cross-field validation

Generated request count:

```text
generatedRequestCount =
    requestsPerSecond × durationSeconds
```

Requirements:

- Use checked `long` multiplication.
- Reject arithmetic overflow.
- The result must not exceed `1,000,000`.

Service slot count:

```text
serviceSlotCount =
    instanceCount × concurrencyPerInstance
```

Requirements:

- Use checked `long` multiplication.
- Reject arithmetic overflow.
- The result must not exceed `100,000`.

Database slot count:

```text
databaseSlotCount =
    maxConcurrentQueries
```

## Load-balancer model

The load balancer is a deterministic, non-contended delay.

Therefore:

- It has no queue.
- It has no concurrency setting.
- It cannot drop requests.
- It cannot create capacity pressure.
- It cannot be selected as the bottleneck.
- Individual service instances are not simulated.
- Round-robin routing is represented by the combined service slot pool.

## Deterministic request generation

Request count:

```text
requestCount =
    requestsPerSecond × durationSeconds
```

Requests use zero-based sequence numbers:

```text
request-0
request-1
...
request-(requestCount - 1)
```

For request sequence `i`:

```text
arrivalTimeNanos =
    floor(i × 1,000,000,000 / requestsPerSecond)
```

Fixed rules:

- The first request arrives at `0 ns`.
- Requests are generated during `[0, durationSeconds)`.
- No request arrives exactly at the traffic endpoint.
- Traffic is constant and evenly spaced.
- The MVP contains no traffic randomness or bursts.
- Time is represented internally using integer nanoseconds.
- Checked arithmetic must be used during arrival calculation.

Example for `3 RPS` over `2 seconds`:

| Request | Arrival time |
|---|---:|
| `request-0` | 0 ns |
| `request-1` | 333,333,333 ns |
| `request-2` | 666,666,666 ns |
| `request-3` | 1,000,000,000 ns |
| `request-4` | 1,333,333,333 ns |
| `request-5` | 1,666,666,666 ns |

## Request lifecycle

The normal request path is:

```text
SCHEDULED
→ LOAD_BALANCER_DELAY
→ SERVICE_WAITING or SERVICE_PROCESSING
→ DATABASE_WAITING or DATABASE_PROCESSING
→ SUCCESS
```

Every request receives exactly one terminal outcome:

```text
SUCCESS
DROPPED
TIMED_OUT
```

A terminal request cannot return to a non-terminal state.

A dropped or timed-out request cannot begin new downstream work.

## Queue semantics

The service and database each have one strict FIFO queue.

### Admission

When a request reaches a constrained component:

1. If a processing slot is available, processing starts immediately.
2. Otherwise, if the queue has space, the request joins the queue.
3. Otherwise, the request becomes `DROPPED` immediately.

### Queue rules

- `queueCapacity` counts waiting requests only.
- Actively processed requests do not consume queue capacity.
- `queueCapacity = 0` means waiting is not allowed.
- FIFO order is determined by:
    1. Queue-entry timestamp
    2. Request sequence number
- Requests cannot overtake one another.
- A released slot admits the oldest valid queued request at the same timestamp.
- If multiple slots become available together, queued requests start in FIFO order.
- Service slots form one shared capacity pool.
- Individual service instances are not tracked separately.
- Entering a queue adds no artificial latency.
- Queue waiting time is the actual interval between queue entry and queue exit.

Queue exit occurs when:

- The request begins processing, or
- The request times out while waiting.

### Completion

Service completion:

1. Releases the service slot.
2. Admits waiting service requests if capacity becomes available.
3. Attempts database admission for the completed request, unless that request is already terminal.

Database completion:

1. Releases the database slot.
2. Admits waiting database requests if capacity becomes available.
3. Marks the completed request as `SUCCESS`, unless it is already terminal.

## Timeout semantics

Every request has one end-to-end deadline:

```text
deadlineNanos =
    arrivalTimeNanos
    + requestTimeoutMillis × 1,000,000
```

The timeout covers:

- Load-balancer delay
- Service queue
- Service processing
- Database queue
- Database processing

The timeout never pauses, extends, or resets.

The MVP has no retries, per-component timeouts, or cancellation grace period.

### Waiting request timeout

When a request times out in the service or database queue:

- It becomes `TIMED_OUT` immediately.
- It is removed from the queue immediately.
- It never starts processing.
- Remaining queued requests retain their FIFO order.

### Active request timeout

When a request times out during active service or database processing:

- It becomes `TIMED_OUT` immediately.
- The underlying server-side work continues.
- Its processing slot remains occupied.
- The slot is released only at the scheduled completion time.
- Completion cannot change the terminal outcome.
- No downstream work begins after the timed-out work completes.

This models a client-side timeout without assuming server-side cancellation.

### Load-balancer timeout

When a request times out during the load-balancer delay:

- It becomes `TIMED_OUT`.
- Its later load-balancer handoff event is ignored.
- No service work begins.

### Deadline equality

Database completion at the deadline counts as success:

```text
databaseCompletionTimeNanos <= deadlineNanos → SUCCESS
databaseCompletionTimeNanos > deadlineNanos  → TIMED_OUT
```

## Deterministic event ordering

Events are ordered by:

1. Event timestamp
2. Event-type priority
3. Request sequence number
4. Event-creation sequence

Event creation sequence is a monotonically increasing number used only as the final deterministic safeguard.

### Same-timestamp priorities

| Priority | Event |
|---:|---|
| 1 | Database processing completion |
| 2 | Service processing completion |
| 3 | Load-balancer delay completion |
| 4 | Request timeout |
| 5 | New request arrival |

Consequences:

- Database completion exactly at the deadline produces `SUCCESS`.
- Existing work releases capacity before new requests arrive.
- Queued requests receive released slots before same-time new arrivals.
- Database capacity is released before same-time service completions attempt database admission.
- Timeouts execute before unrelated same-time arrivals.
- Otherwise identical events are handled by ascending request sequence.

### Zero-duration processing

If a stage has `0 ms` processing time:

- Its completion is scheduled at the same timestamp.
- The newly scheduled completion follows the normal event priorities.
- Same-time events continue until no completion event remains.
- Processing remains finite because each event moves a request forward or makes it terminal.

## Measurement window

Traffic endpoint:

```text
trafficEndTimeNanos =
    durationSeconds × 1,000,000,000
```

Final request terminal time:

```text
finalRequestTerminalTimeNanos =
    latest time any request becomes SUCCESS, DROPPED, or TIMED_OUT
```

Final active-work release time:

```text
finalWorkReleaseTimeNanos =
    latest scheduled completion time of any service or database work
    that started, including work belonging to timed-out requests;
    0 if no service or database work started
```

Simulation endpoint:

```text
simulationEndTimeNanos =
    max(
        trafficEndTimeNanos,
        finalRequestTerminalTimeNanos,
        finalWorkReleaseTimeNanos
    )
``` 

The engine stops generating arrivals at the traffic endpoint but continues until:

- Every generated request is terminal, and
- All active work has released its occupied slots.

The measurement window is:

```text
[0, simulationEndTimeNanos]
```

This prevents throughput and utilization from being overstated when work continues after traffic generation stops.

## Metrics

### Outcome counts

```text
totalRequests =
    successfulRequests
    + droppedRequests
    + timedOutRequests
```

Every generated request is counted exactly once.

### Outcome rates

```text
successRate =
    successfulRequests / totalRequests

dropRate =
    droppedRequests / totalRequests

timeoutRate =
    timedOutRequests / totalRequests
```

Rates are returned as decimals from `0.0` to `1.0`.

### Offered load

```text
offeredLoadRps =
    totalRequests / trafficDurationSeconds
```

### Successful throughput

```text
simulationDurationSeconds =
    simulationEndTimeNanos / 1,000,000,000

successfulThroughputRps =
    successfulRequests / simulationDurationSeconds
```

Throughput uses the complete measurement window, including drain time.

### Successful-request latency

Only `SUCCESS` requests are included.

```text
latencyNanos =
    databaseCompletionTimeNanos - arrivalTimeNanos
```

The result reports:

- Minimum
- Average
- Maximum
- P50
- P95
- P99

Average:

```text
averageLatencyNanos =
    sum(successful latency values) / successfulRequests
```

Percentiles use the nearest-rank method:

```text
sortedIndex =
    ceil(percentile × successfulRequests) - 1
```

If no request succeeds:

- `sampleCount` is `0`.
- All latency values are `null`.

### Component utilization

For the service and database:

```text
utilization =
    totalBusySlotTimeNanos
    / (slotCount × simulationEndTimeNanos)
```

Rules:

- Utilization is returned from `0.0` to `1.0`.
- Busy time includes work continuing after client timeout.
- Queue waiting is not busy time.
- Zero-duration processing contributes zero busy time.
- The load balancer has no utilization metric.

### Component queue metrics

For both service and database:

- `enqueuedCount`: number of requests successfully admitted to the waiting queue.
- `maximumDepth`: greatest number of waiting requests after any queue mutation.
- `totalWaitNanos`: combined waiting time of all admitted requests, including requests that time out while waiting.
- `averageWaitNanos`: average waiting time across all admitted requests.
- `queueTimedOutCount`: admitted requests that time out before processing begins.
- `firstGrowthTimeNanos`: first timestamp at which queue depth changes from zero to a positive value.

Queue wait for one admitted request:

```text
queueWaitNanos =
    queueExitTimeNanos - queueEntryTimeNanos
```

Average wait:

```text
averageWaitNanos =
    totalWaitNanos / enqueuedCount
```

If no request entered the queue:

```text
averageWaitNanos = 0.000000
firstGrowthTimeNanos = null
```

Component-level capacity metrics additionally include:

- `droppedCount`
- `processingTimedOutCount`
- `firstCapacityPressureTimeNanos`

### Timeout attribution

Every timed-out request is attributed exactly once to:

```text
LOAD_BALANCER_DELAY
SERVICE_QUEUE
SERVICE_PROCESSING
DATABASE_QUEUE
DATABASE_PROCESSING
```

The following invariant must hold:

```text
sum(timeout counts by location) =
    timedOutRequests
```

## Bottleneck selection

Only these components are eligible:

```text
SERVICE
DATABASE
```

### Candidate qualification

A component becomes a bottleneck candidate if at least one request:

- Enters its queue
- Is dropped because its slots and queue are full
- Times out while waiting in its queue

```text
firstCapacityPressureTimeNanos =
    earliest queue entry or capacity-caused drop
```

Direct drops count as capacity pressure even when queue capacity is zero.

High utilization alone does not make a component a bottleneck.

### Selection rules

If neither component qualifies:

```text
component = NONE
reasonCode = NO_CAPACITY_PRESSURE
```

If only one qualifies, select it with:

```text
reasonCode = ONLY_CANDIDATE
```

If both qualify, compare in this order:

1. Earlier `firstCapacityPressureTimeNanos`
2. Higher `droppedCount`
3. Higher `queueTimedOutCount`
4. Greater `totalQueueWaitNanos`
5. Higher `utilization`
6. `SERVICE` before `DATABASE`

The first unequal comparison decides the result.

### Reason codes

```text
NO_CAPACITY_PRESSURE
ONLY_CANDIDATE
EARLIER_CAPACITY_PRESSURE
MORE_DROPS
MORE_QUEUE_TIMEOUTS
GREATER_TOTAL_QUEUE_WAIT
HIGHER_UTILIZATION
SERVICE_PATH_ORDER_TIEBREAK
```

Bottleneck explanations must use deterministic templates and measured values. They must not be generated by an LLM.

## Result contract

The engine returns one `SimulationResult`:

```text
SimulationResult
├── contractVersion
├── provenance
├── input
├── timing
├── traffic
├── outcomes
├── throughput
├── latency
├── timeouts
├── components
└── bottleneck
```

Representative result:

```json
{
  "contractVersion": "1.0.0",
  "provenance": {
    "architectureVersion": 1,
    "scenarioVersion": 1,
    "componentModelVersion": "fixed-four-stage-v1",
    "engineVersion": "0.1.0"
  },
  "input": {
    "traffic": {
      "requestsPerSecond": 1,
      "durationSeconds": 2,
      "requestTimeoutMillis": 1000
    },
    "loadBalancer": {
      "processingLatencyMillis": 10
    },
    "service": {
      "instanceCount": 1,
      "processingTimeMillis": 20,
      "concurrencyPerInstance": 1,
      "queueCapacity": 0
    },
    "database": {
      "queryProcessingTimeMillis": 30,
      "maxConcurrentQueries": 1,
      "queueCapacity": 0
    }
  },
  "timing": {
    "trafficStartTimeNanos": 0,
    "trafficEndTimeNanos": 2000000000,
    "simulationEndTimeNanos": 2000000000,
    "simulationDurationNanos": 2000000000
  },
  "traffic": {
    "generatedRequestCount": 2,
    "offeredLoadRps": 1.000000
  },
  "outcomes": {
    "totalRequests": 2,
    "successfulRequests": 2,
    "droppedRequests": 0,
    "timedOutRequests": 0,
    "successRate": 1.000000,
    "dropRate": 0.000000,
    "timeoutRate": 0.000000
  },
  "throughput": {
    "successfulRequestsPerSecond": 1.000000
  },
  "latency": {
    "sampleCount": 2,
    "minimumNanos": 60000000,
    "averageNanos": 60000000.000000,
    "maximumNanos": 60000000,
    "p50Nanos": 60000000,
    "p95Nanos": 60000000,
    "p99Nanos": 60000000
  },
  "timeouts": {
    "loadBalancerDelay": 0,
    "serviceQueue": 0,
    "serviceProcessing": 0,
    "databaseQueue": 0,
    "databaseProcessing": 0
  },
  "components": {
    "service": {
      "slotCount": 1,
      "totalBusySlotTimeNanos": 40000000,
      "utilization": 0.020000,
      "droppedCount": 0,
      "processingTimedOutCount": 0,
      "firstCapacityPressureTimeNanos": null,
      "queue": {
        "enqueuedCount": 0,
        "maximumDepth": 0,
        "totalWaitNanos": 0,
        "averageWaitNanos": 0.000000,
        "queueTimedOutCount": 0,
        "firstGrowthTimeNanos": null
      }
    },
    "database": {
      "slotCount": 1,
      "totalBusySlotTimeNanos": 60000000,
      "utilization": 0.030000,
      "droppedCount": 0,
      "processingTimedOutCount": 0,
      "firstCapacityPressureTimeNanos": null,
      "queue": {
        "enqueuedCount": 0,
        "maximumDepth": 0,
        "totalWaitNanos": 0,
        "averageWaitNanos": 0.000000,
        "queueTimedOutCount": 0,
        "firstGrowthTimeNanos": null
      }
    }
  },
  "bottleneck": {
    "component": "NONE",
    "reasonCode": "NO_CAPACITY_PRESSURE",
    "explanation": "No service or database capacity pressure was observed.",
    "evidence": {
      "service": {
        "candidate": false,
        "firstCapacityPressureTimeNanos": null,
        "droppedCount": 0,
        "queueTimedOutCount": 0,
        "totalQueueWaitNanos": 0,
        "utilization": 0.020000
      },
      "database": {
        "candidate": false,
        "firstCapacityPressureTimeNanos": null,
        "droppedCount": 0,
        "queueTimedOutCount": 0,
        "totalQueueWaitNanos": 0,
        "utilization": 0.030000
      }
    }
  }
}
```

If no request succeeds, latency uses:

```json
{
  "sampleCount": 0,
  "minimumNanos": null,
  "averageNanos": null,
  "maximumNanos": null,
  "p50Nanos": null,
  "p95Nanos": null,
  "p99Nanos": null
}
```

## Provenance

Architecture and scenario versions are supplied by the application layer.

The pure simulation engine must not generate:

- Database IDs
- Run IDs
- Wall-clock timestamps
- Random values
- Other nondeterministic metadata

The simulation engine is invoked with:

```text
simulate(SimulationInput input, SimulationProvenance provenance)
```

`SimulationProvenance` is execution context supplied by the application layer. It is not part of the user-editable simulation input.

## Numeric rules

- Counts use signed 64-bit integers.
- Whole nanosecond values use signed 64-bit integers.
- Multiplication and addition use checked arithmetic.
- Derived decimal values use six decimal places.
- Decimal rounding uses `HALF_UP`.
- Percentiles are calculated before output rounding.
- Results must never contain `NaN` or infinity.
- Only explicitly documented fields may be `null`.
- Validated normalized input is returned with the result.
- Identical input and provenance must produce an identical result.
