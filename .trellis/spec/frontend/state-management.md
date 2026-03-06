# State Management Guidelines (Embedded Application Layer)

> How device state is owned, mutated, and synchronized in the firmware.
> There is no React/Redux here — state is managed through C global structs and static variables.

---

## State Categories

| Category | Where Stored | Scope | Example |
|----------|-------------|-------|---------|
| Device command state | `g_cmd` (global struct) | Cross-module | `g_cmd.led_on`, `g_cmd.ac_on` |
| Dirty flag | `g_cmd_dirty` (global volatile) | Cross-module | Triggers cloud report |
| Sensor cache | `s_xxx` (static in Scheduler.c) | Scheduler only | `s_temp`, `s_humi`, `s_water` |
| Manual-lock flags | `s_xxx_manual_off` (static) | Scheduler only | `s_ac_manual_off` |
| Driver internal state | `s_xxx` (static in each .c file) | Driver only | `s_pwm_cnt`, `s_curtain_is_open` |
| ISR state | `volatile` statics in driver .c | ISR + task | `rx_buf`, `tx_done` |
| SysTick counter | `g_tick_ms` (global volatile) | All | Used by Scheduler_Run() |

---

## Single Source of Truth: `g_cmd`

`DeviceCmd_t g_cmd` in `uart_esp.c` is the canonical device state.
All tasks read from it. State mutations happen in:
- `uart_esp_process()` → on new cloud command
- `Task_HardwareCtrl()` → auto door-close countdown
- `Task_EspReport()` → temperature/humidity auto-control

```c
// The only way to change device state + trigger a report:
g_cmd.ac_on = 1;
g_cmd_dirty = true;
```

---

## Manual-Lock Pattern

When the user explicitly turns something off, a manual-lock flag prevents auto-logic from
re-enabling it:

```c
// In Task_EspProcess — detect manual-off from APP:
if (old_ac_on && !g_cmd.ac_on)   s_ac_manual_off = 1;  // user turned off → lock
if (!old_ac_on && g_cmd.ac_on)   s_ac_manual_off = 0;  // user turned on  → unlock

// In Task_EspReport — auto-logic respects the lock:
if (s_temp > 25.0f && !g_cmd.ac_on && !s_ac_manual_off) {
    g_cmd.ac_on = 1;
    g_cmd_dirty = true;
}
```

**Rule**: Never add auto-control logic without considering whether a manual-lock flag is needed.

---

## Driver Internal State

Drivers maintain their own minimal state as `static` variables in their `.c` file.
This state is not accessible outside the driver.

```c
// fan.c — internal duty cycle state
static uint8_t  s_duty     = 0;   // 0=off
static uint32_t s_tick_cnt = 0;   // PWM counter (incremented in fan_tick)
```

---

## State Visibility Rules

| State | Can be read by | Can be written by |
|-------|---------------|------------------|
| `g_cmd` | All tasks, `uart_esp_report_all` | `uart_esp_process`, task auto-logic |
| `g_cmd_dirty` | Scheduler / `do_report` | All tasks that change state |
| `s_temp`, `s_humi` | `Task_EspReport`, `do_report` | Only `Task_EspReport` |
| `s_door_close_cnt` | Only `Task_HardwareCtrl` | `Task_Fingerprint` (sets it), `Task_HardwareCtrl` (decrements) |
| Driver static vars | Only that driver's `.c` | Only that driver's `.c` |

---

## Common Mistakes

- ❌ Reading `g_tick_ms` twice in one expression — it may change between reads (use a local copy)
  ```c
  // WRONG:
  if (g_tick_ms - last > g_tick_ms / 2) { ... }
  // CORRECT:
  uint32_t now = g_tick_ms;
  if (now - last > period) { ... }
  ```
- ❌ Adding a new global variable when a static local suffices
- ❌ Letting two tasks both write to the same `g_cmd` field without coordination
- ❌ Missing `g_cmd_dirty = true` after mutating `g_cmd` in auto-logic
