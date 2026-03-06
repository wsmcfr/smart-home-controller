# Directory Structure Guidelines (Application / Scheduler Layer)

> In this embedded project, "frontend" = the application logic layer: Scheduler.c and the
> task functions that orchestrate hardware based on cloud commands.
> This is NOT a web frontend. There is no UI in the firmware itself.

---

## Application Layer Layout

```
User/
├── System.h          # Common includes, g_tick_ms extern — include in all modules
├── Scheduler.h       # task_t struct definition + public API (System_Init, Scheduler_Run)
└── Scheduler.c       # ALL application logic lives here:
                      #   - Static sensor cache variables (s_xxx)
                      #   - Manual-lock flags (s_xxx_manual_off)
                      #   - Scheduler_Task[] table
                      #   - System_Init() — calls all driver inits
                      #   - Scheduler_Run() — the main poll loop
                      #   - Task_EspProcess()   @ 20ms
                      #   - Task_HardwareCtrl() @ 50ms
                      #   - Task_EspReport()    @ 5000ms
                      #   - Task_Fingerprint()  @ 200ms
```

---

## Scheduler Task Table

All tasks are declared in `Scheduler_Task[]` in `Scheduler.c`:

```c
task_t Scheduler_Task[] =
{
    /* function            period(ms)  last_time */
    {Task_EspProcess,      20,         0},
    {Task_HardwareCtrl,    50,         0},
    {Task_EspReport,       5000,       0},
    {Task_Fingerprint,     200,        0},
};
```

**Rule**: New tasks are added to this table. Do NOT create new scheduler files.

---

## Task Function Naming

| Convention | Example |
|------------|---------|
| Task functions are `static void Task_PascalCase(void)` | `static void Task_EspProcess(void)` |
| Declared at the top of `Scheduler.c` before the table | `static void Task_Xxx(void);` |
| Implemented at the bottom of `Scheduler.c` | After the scheduler infrastructure |

---

## Auto-Logic Placement

All automatic control logic (temperature-triggered AC, rain-triggered window close, etc.)
belongs in `Task_EspReport()` or `Task_HardwareCtrl()` in `Scheduler.c`.
Do NOT put auto-logic inside driver files.

---

## Module Responsibility Boundaries

| Layer | Responsibility |
|-------|---------------|
| `User/App/*.c` (drivers) | Only hardware I/O: read sensors, set GPIO/PWM, parse/format data |
| `Scheduler.c` tasks | Decision making: when to turn on AC, when to close window, how to respond to commands |
| `hal_entry.c` | Only boot sequence: FSP init + SysTick + `System_Init()` + `while(1)` loop |

---

## Examples of Good Structure

- `Task_HardwareCtrl` applies `g_cmd` to all hardware each 50ms — stateless, just syncs
- `Task_EspReport` reads sensors, runs auto-logic, then reports — state mutation here
- `Task_EspProcess` parses commands, updates manual-lock flags — parsing only in this task
