# Quality Guidelines (Embedded Firmware / Driver Layer)

> Code quality standards for RA6M5 firmware development with Keil MDK.

---

## Forbidden Patterns

| Pattern | Why Forbidden | Alternative |
|---------|--------------|-------------|
| `malloc` / `free` | No heap management in bare-metal | Use static arrays or stack variables |
| `printf` | Not mapped to output | Use `my_printf()` (debug only) |
| `while(1)` in driver | Blocks the scheduler | Use timeout loop or return error code |
| Modifying `ra_gen/` | FSP regeneration will overwrite | Edit via Smart Configurator GUI |
| ISR calling blocking functions | Causes missed ticks | ISR only sets flags or writes to ring buffer |
| `volatile` missing on ISR-shared vars | Compiler optimization bugs | Always declare `volatile` for ISR-touched vars |

---

## Required Patterns

### 1. ISR Functions Must Be Minimal

```c
// CORRECT — uart_esp_callback: only buffer write + flag set
void uart_esp_callback(uart_callback_args_t *p_args) {
    if (p_args->event == UART_EVENT_RX_CHAR) {
        uint32_t next = (rx_head + 1) % RX_BUF;
        if (next != rx_tail) {
            rx_buf[rx_head] = (uint8_t)p_args->data;
            rx_head = next;
        }
    }
}
// WRONG: parsing JSON inside ISR
```

### 2. Tick Functions Must Be Very Short

Functions called from `SysTick_Handler` (every 1ms) must complete in < 10µs:
- `servo_tick()` — only GPIO level toggle based on counter
- `curtain_tick()` — only decrement a counter
- `fan_tick()` — only GPIO level toggle

```c
// CORRECT — fan_tick() pattern
void fan_tick(void) {
    s_tick_cnt++;
    if (s_tick_cnt >= 20) s_tick_cnt = 0;
    uint8_t level = (s_tick_cnt < s_duty) ? 1 : 0;
    R_IOPORT_PinWrite(..., level);
}
```

### 3. Section Headers for Readability

Use section comment blocks consistently:

```c
/* ===================================================
 * Section Name
 * =================================================== */
```

### 4. Header File Structure

Every driver header must follow this template:

```c
/**
 * @file module.h
 * @brief One-line description
 */
#ifndef MODULE_H_
#define MODULE_H_

#include "../System.h"

#ifdef __cplusplus
extern "C" {
#endif

/* Pin definitions */
#define MODULE_PIN  BSP_IO_PORT_XX_PIN_YY

/* Public API */
void module_init(void);
void module_do_something(uint8_t param);

#ifdef __cplusplus
}
#endif

#endif /* MODULE_H_ */
```

### 5. Float in snprintf Requires (double) Cast

```c
// CORRECT
snprintf(buf, sz, "%.1f", (double)my_float_var);
// WRONG (may produce wrong output with some ARM toolchains)
snprintf(buf, sz, "%.1f", my_float_var);
```

---

## Build Requirements

- Compiler: ARM Compiler 6 (armclang) via Keil MDK
- C standard: C99 (use `stdint.h`, `stdbool.h`, `stddef.h`)
- Warnings: treat all warnings as errors (do not suppress warnings with casts unless necessary)
- Stack size: do not allocate large arrays on the stack inside tasks; use static or global

---

## Code Review Checklist

Before committing driver code:
- [ ] No `malloc`/`free`
- [ ] ISR callback only sets flags or writes to ring buffer
- [ ] All ISR-shared variables declared `volatile`
- [ ] `snprintf` floats cast to `(double)`
- [ ] No blocking loops in ISR-called tick functions
- [ ] Header guard present and follows `FILENAME_H_` convention
- [ ] `#ifdef __cplusplus extern "C" { #endif` in all headers
- [ ] Pin `#define` macros present for all hardware pins
- [ ] New driver added to `System_Init()` in `Scheduler.c`
