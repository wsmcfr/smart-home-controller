# Hardware State & Global Data Guidelines (Embedded)

> This project has no traditional database. This file documents how device state, sensor data,
> and persistent config are managed in the embedded firmware.

---

## Overview

There is no database or filesystem. All runtime state lives in:
1. **Global command struct** (`g_cmd` in `uart_esp.h`) — the single source of truth for device state
2. **Static module-level variables** in each driver (prefixed `s_`)
3. **Volatile ISR-shared variables** (prefixed `g_`, declared `volatile`)

---

## Global Command Struct (`g_cmd`)

The `DeviceCmd_t g_cmd` struct in `uart_esp.c` is the central state store.
All tasks read from it; only `uart_esp_process()` and auto-logic in tasks write to it.

```c
// uart_esp.h — the single source of truth for device state
typedef struct {
    uint8_t  led_on;
    uint8_t  led_brightness;    // 0-100
    char     led_mode[16];      // "daily","movie","party","night","festival","custom"
    uint8_t  fan_speed;         // 0=off, 1/2/3=speed level
    uint8_t  heater_on;
    float    heater_target_temp;
    uint8_t  window_open;
    uint8_t  curtain_open;
    uint8_t  ac_on;
    uint8_t  ac_speed;
    uint8_t  humidifier_on;
    uint8_t  door_open;
    uint8_t  enroll_fp;         // 1=start enrollment, auto-cleared after use
    uint8_t  fp_enroll_id;      // fingerprint library slot (0~199)
} DeviceCmd_t;

extern DeviceCmd_t g_cmd;
extern volatile bool g_cmd_dirty;  // set true when state changes; cleared after report
```

---

## Variable Naming Conventions

| Prefix | Meaning | Declared as | Example |
|--------|---------|-------------|---------|
| `g_` | Global, cross-module | `extern` in header | `g_tick_ms`, `g_cmd` |
| `s_` | Static, file-scope only | `static` in `.c` | `s_temp`, `s_rain` |
| `volatile` | Modified in ISR context | `volatile` keyword | `volatile uint32_t g_tick_ms` |

---

## Dirty Flag Pattern

When state changes, set `g_cmd_dirty = true`. The scheduler will call `do_report()` which
sends the full state to Huawei Cloud via ESP8266, then clears the flag.

```c
// Correct pattern for state mutation:
g_cmd.door_open = 1;
g_cmd_dirty = true;   // triggers immediate cloud report
```

---

## Sensor Data Caching

Sensor readings are cached as `static float s_xxx` in `Scheduler.c`.
On read failure, the previous valid value is kept (never reset to 0).

```c
// Correct: keep last value on failure
float t = s_temp, h = s_humi;
if (dht11_read(&t, &h) == DHT11_OK) {
    s_temp = t;
    s_humi = h;
}
// Wrong: do NOT write 0 on failure
```

---

## FSP Peripheral Instances

FSP generates named instances for each peripheral (UART, SPI, etc.) in `ra_gen/`.
Always reference them via the generated extern:

```c
extern uart_instance_t const g_uart_esp;
g_uart_esp.p_api->open(g_uart_esp.p_ctrl, g_uart_esp.p_cfg);
```

---

## Common Mistakes

- ❌ Writing sensor data directly to `g_cmd` instead of using `s_xxx` cache variables
- ❌ Forgetting to set `g_cmd_dirty = true` after changing `g_cmd` fields in auto-logic
- ❌ Reading `g_tick_ms` without storing it in a local variable first (race condition in multi-check code)
- ❌ Modifying FSP-generated files in `ra_gen/` directly
