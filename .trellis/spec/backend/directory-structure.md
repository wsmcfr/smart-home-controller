# Directory Structure Guidelines (Embedded Firmware / Driver Layer)

> This project is a Renesas RA6M5 embedded firmware for a smart home controller, built with Keil MDK.
> "Backend" in this project = HAL entry + peripheral driver layer (User/App/).

---

## Project Layout

```
0301_mdk_demo/
├── src/                        # HAL entry points (FSP generated entry)
│   ├── hal_entry.c             # Main entry: SysTick config, System_Init(), while(1)
│   └── hal_warmstart.c         # Warm-start hook (FSP, do not modify)
├── User/                       # User application code
│   ├── System.h                # Common includes + global extern (g_tick_ms)
│   ├── Scheduler.h             # task_t struct, Scheduler_Run/System_Init declarations
│   ├── Scheduler.c             # Scheduler loop + all Task_Xxx implementations
│   └── App/                   # Peripheral drivers (one .c + one .h per peripheral)
│       ├── uart_esp.c/h        # ESP8266 UART + JSON command protocol
│       ├── relay.c/h           # GPIO relay control (4-channel)
│       ├── servo.c/h           # SG90 software PWM (door + window)
│       ├── fan.c/h             # L298N fan speed (software PWM via SysTick)
│       ├── curtain.c/h         # DC motor curtain open/close + auto-stop
│       ├── ws2812b.c/h         # WS2812B LED strip modes & colors
│       ├── dht11.c/h           # DHT11 temperature & humidity (blocks ~25ms)
│       ├── ds18b20.c/h         # DS18B20 water temperature (blocks ~750ms)
│       ├── rain_sensor.c/h     # Rain detection GPIO input
│       └── fingerprint.c/h     # UART fingerprint module (SCI3, enroll + identify)
├── ra/                         # FSP library source (DO NOT EDIT)
├── ra_gen/                     # FSP auto-generated code (DO NOT EDIT)
├── ra_cfg/                     # FSP configuration (edit only via Smart Configurator)
└── .trellis/                   # Trellis AI project management
```

---

## File Naming Conventions

| Layer | Convention | Example |
|-------|-----------|---------|
| Peripheral driver | `snake_case.c/.h` | `uart_esp.c`, `rain_sensor.h` |
| Header guard (FSP style) | `FILENAME_H_` | `#ifndef RELAY_H_` |
| Header guard (old style) | `__FILENAME_H__` | `#ifndef __SCHEDULER_H__` |
| Task functions | `Task_PascalCase` (static) | `static void Task_EspProcess(void)` |
| Init functions | `module_init()` | `relay_init()`, `servo_init()` |
| Tick functions (ISR-called) | `module_tick()` | `servo_tick()`, `fan_tick()` |

---

## Key Architectural Rules

1. **One peripheral = one `.c` + one `.h` file** in `User/App/`
2. **`System.h` is the only shared header** — all App headers include it via `"../System.h"`
3. **`hal_entry.c` is minimal**: only SysTick config + `System_Init()` + `Scheduler_Run()` loop
4. **FSP files (`ra/`, `ra_gen/`) must never be manually edited** — use Smart Configurator GUI
5. **Pin definitions belong in the driver's own `.h` file** as `#define` macros

---

## Where to Add New Code

| What to add | Where |
|-------------|-------|
| New peripheral driver | `User/App/new_driver.c` + `User/App/new_driver.h` |
| New scheduled task | `static void Task_Xxx(void)` in `Scheduler.c` + register in `Scheduler_Task[]` |
| New global shared constant | `User/System.h` (only if truly cross-module) |
| New FSP peripheral (UART, Timer...) | `ra_cfg/` via Smart Configurator only |

---

## Real Examples

- Well-organized driver: `User/App/relay.c` + `User/App/relay.h`
- ISR + task split pattern: `User/App/servo.c` (tick in SysTick) + `servo_set_door()` called from task
- Global command struct: `uart_esp.h` → `DeviceCmd_t g_cmd` shared across all tasks
