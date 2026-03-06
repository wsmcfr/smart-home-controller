# Logging Guidelines (Embedded Firmware)

> This firmware has no filesystem. "Logging" means sending data to ESP8266 via UART,
> which forwards it to Huawei Cloud MQTT. Debug output uses the same UART channel.

---

## Overview

| Method | Purpose | When to Use |
|--------|---------|-------------|
| `uart_esp_report_all()` | Report full device state to cloud | Periodic (5s) or on state change |
| `uart_esp_report_sensors()` | Report only sensor data | Lightweight periodic update |
| `my_printf()` | Debug output to ESP8266 serial | Development/debug only |

---

## Reporting Protocol (the "log" channel)

All reports are JSON lines terminated with `\n`, sent at 115200 baud to ESP8266:

```c
// Full state report — uart_esp.c: uart_esp_report_all()
// Format:
{
  "temperature": 25.5,
  "humidity": 60.0,
  "water_temp": 50.0,
  "heater_temp": 50.0,
  "led_brightness": 80,
  "door_state": "open",
  "window_state": "close",
  "curtain_state": "close",
  "led_mode": "daily",
  "led_on": true,
  "heater_on": false,
  "ac_on": true,
  "humidifier_on": false,
  "rain_detected": false,
  "fp_enrolling": false,
  "fp_enroll_step": 0
}
```

**Rule**: Field names in the JSON must exactly match the Huawei Cloud device model property names.

---

## When to Report (Trigger Policy)

| Trigger | Mechanism |
|---------|-----------|
| Periodic (every 5s) | `Task_EspReport` in scheduler table at 5000ms |
| On command received | `g_cmd_dirty = true` in `uart_esp_process()` → `do_report()` |
| On sensor state change | `g_cmd_dirty = true` in task (e.g. rain state change) |
| On auto-logic action | `g_cmd_dirty = true` when auto-close door / auto-open AC |

After any immediate report, reset the 5s timer to avoid duplicate reporting:
```c
Scheduler_Task[2].last_time = g_tick_ms;  // Task_EspReport is index 2
```

---

## Debug Logging (`my_printf`)

Use `my_printf()` for development debug only — it blocks on UART TX:

```c
my_printf("DHT11 read failed\n");
my_printf("FP enrolled id=%d\n", id);
```

- **Do NOT leave `my_printf` calls in production code** — they add latency to tasks
- **Never call from ISR context** (`SysTick_Handler`, `uart_esp_callback`)

---

## What NOT to Do

- ❌ Do NOT log floating-point values without casting to `double` in `snprintf`
  ```c
  // WRONG:
  snprintf(buf, sz, "%.1f", my_float);
  // CORRECT:
  snprintf(buf, sz, "%.1f", (double)my_float);
  ```
- ❌ Do NOT use `printf` — it is not mapped to any output on this MCU
- ❌ Do NOT add log calls inside `SysTick_Handler` or any ISR
- ❌ Do NOT send partial JSON — always ensure the full JSON object fits in `buf` before sending
