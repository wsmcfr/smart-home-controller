# Quality Guidelines (Application / Scheduler Layer)

> Code quality standards for `Scheduler.c` and the task/auto-logic layer.

---

## Forbidden Patterns

| Pattern | Why | Alternative |
|---------|-----|-------------|
| Sensor read inside a fast task (20ms/50ms) | Blocks the scheduler (DHT11=25ms, DS18B20=750ms) | Only in `Task_EspReport` (5s period) |
| Auto-logic without manual-lock check | Overrides user's explicit command | Always check `s_xxx_manual_off` flag |
| Direct `Scheduler_Task[N]` index hardcode for reset | Brittle if table reordered | Use a named constant or search by pointer |
| Business logic in driver files (`User/App/`) | Violates layer separation | Put logic in `Scheduler.c` tasks |
| Global variable for state that only one task needs | Pollutes namespace | Use `static` at file scope |

---

## Required Patterns

### 1. Auto-Logic Must Check Manual-Lock Flags

```c
// CORRECT
if (s_temp > 25.0f && !g_cmd.ac_on && !s_ac_manual_off) {
    g_cmd.ac_on = 1;
    g_cmd_dirty = true;
}

// WRONG — ignores user's manual-off command
if (s_temp > 25.0f && !g_cmd.ac_on) {
    g_cmd.ac_on = 1;
    g_cmd_dirty = true;
}
```

### 2. Snapshot `g_tick_ms` to a Local Variable

```c
// CORRECT — Scheduler_Run()
uint32_t now = g_tick_ms;
if (now - Scheduler_Task[i].last_time >= Scheduler_Task[i].current_time) { ... }

// WRONG — g_tick_ms could increment between reads
if (g_tick_ms - Scheduler_Task[i].last_time >= ...) { ... }
```

### 3. Clear One-Shot Commands After Handling

```c
// CORRECT — Task_Fingerprint()
if (g_cmd.enroll_fp && !g_fp_enrolling) {
    fp_enroll_start(g_cmd.fp_enroll_id);
    g_cmd.enroll_fp = 0;   // clear: prevent re-trigger next 200ms call
    g_cmd_dirty = true;
    return;
}
```

### 4. Reset Periodic Report Timer After Immediate Report

When `do_report()` is called immediately (e.g. on new command), reset the 5s periodic timer:

```c
do_report();
Scheduler_Task[2].last_time = g_tick_ms;   // prevent double-report within 5s
```

### 5. Use `static void` for All Task Functions

All task functions are internal to `Scheduler.c` — they must be `static`:

```c
static void Task_EspProcess(void);    // forward declaration at top
static void Task_EspReport(void);
static void Task_HardwareCtrl(void);
static void Task_Fingerprint(void);
```

---

## Task Period Guidelines

| Task | Period | Rationale |
|------|--------|-----------|
| ESP command processing | 20ms | Responsive to commands without over-polling |
| Hardware control sync | 50ms | Fast enough for smooth PWM updates |
| Sensor read + cloud report | 5000ms | DHT11 (25ms) + DS18B20 (750ms) blocking; cloud doesn't need faster |
| Fingerprint detect | 200ms | Balance between responsiveness and fingerprint module speed |

---

## Code Review Checklist (Application Layer)

Before committing task or auto-logic code:
- [ ] Blocking sensor reads only in 5s period task
- [ ] Auto-control logic includes manual-lock flag check
- [ ] One-shot commands (like `enroll_fp`) cleared after first handling
- [ ] `g_cmd_dirty = true` set after all `g_cmd` mutations
- [ ] `g_tick_ms` read into local `now` variable before use
- [ ] New task added to `Scheduler_Task[]` with correct period
- [ ] New driver `init()` called in `System_Init()`
- [ ] No business logic added to driver files in `User/App/`
