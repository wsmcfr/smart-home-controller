# Task / Module Component Guidelines (Embedded Application Layer)

> In this project, "components" are scheduler tasks and driver modules — the building blocks
> of the application. This file documents how they are structured and composed.

---

## Scheduler Task Structure (The "Component" Pattern)

Each task follows this structure in `Scheduler.c`:

```c
/* -------------------------------------------------------
 * TaskN: One-line description (every Xms)
 * Additional notes about what this task does
 * ------------------------------------------------------- */
static void Task_Xxx(void)
{
    // 1. Read inputs (from g_cmd, sensors, or cached s_xxx)
    // 2. Compute / make decisions
    // 3. Write outputs (to g_cmd, hardware drivers, g_cmd_dirty)
}
```

**Real example**: `Task_HardwareCtrl` in `Scheduler.c:140`

---

## Driver Module Structure (The "Component" Pattern)

Each peripheral driver follows this structure:

```
User/App/module.h    — public interface (pin defines + API declarations)
User/App/module.c    — implementation (static internals + public functions)
```

### Public API Naming

| Function type | Naming | Example |
|---------------|--------|---------|
| Initialize | `module_init()` | `relay_init()` |
| Set/control | `module_set_xxx()` | `relay_set()`, `servo_set_door()` |
| Read/get | `module_read()` | `rain_sensor_read()` |
| ISR tick | `module_tick()` | `servo_tick()`, `fan_tick()` |
| Apply state | `module_apply()` | `ws2812_apply()`, `curtain_apply()` |
| Start process | `module_xxx_start()` | `fp_enroll_start()` |

---

## Driver Composition Rules

1. **Drivers do not call other drivers** — only `Scheduler.c` tasks coordinate between drivers
2. **Drivers do not read `g_cmd`** directly — tasks pass the needed value as a parameter
3. **Exception**: `uart_esp.c` reads `g_fp_enrolling` and `g_curtain_is_open` via `extern` for reporting — these are state-observation only

---

## ISR-Task Split Pattern

For hardware requiring both an ISR callback and a task interface:

```
ISR (SysTick_Handler):     calls servo_tick()      → modifies GPIO
Task (Task_HardwareCtrl):  calls servo_set_door()  → sets target angle

ISR (uart_esp_callback):   writes to ring buffer
Task (Task_EspProcess):    calls uart_esp_process() → reads buffer, parses JSON
```

This split keeps ISRs short and tasks manageable.

---

## State Flags Between Tasks

When a task needs to signal another task, use a static flag or modify `g_cmd`:

```c
// Pattern: ISR/tick sets flag, task reads it
// Example: door auto-close countdown
static uint32_t s_door_close_cnt = 0;   // set by Task_Fingerprint
// consumed by Task_HardwareCtrl

// Pattern: cloud command triggers one-time action
g_cmd.enroll_fp = 1;    // set by uart_esp_process
// consumed and cleared by Task_Fingerprint:
g_cmd.enroll_fp = 0;    // clear after handling
```

---

## Common Mistakes

- ❌ Putting auto-control logic inside driver `.c` files — it belongs in `Scheduler.c` tasks
- ❌ Creating a new task outside `Scheduler_Task[]` (e.g. a separate timer callback)
- ❌ Having tasks depend on the execution order — each task must be self-contained
- ❌ Reading a sensor inside `Task_HardwareCtrl` — sensor reads belong in `Task_EspReport`
- ❌ Long blocking operations (DHT11: 25ms, DS18B20: 750ms) in fast tasks (20ms/50ms period)
