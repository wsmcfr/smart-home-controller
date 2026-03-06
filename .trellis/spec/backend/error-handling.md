# Error Handling Guidelines (Embedded Firmware)

> How errors are defined, propagated, and handled in this RA6M5 firmware project.

---

## Overview

This is a bare-metal embedded project. Error handling follows the C enum return-code pattern.
There are no exceptions, no crash reporters — errors are either retried, or the last valid value
is silently retained.

---

## Error Type Pattern

Each driver defines its own error enum in its header:

```c
// dht11.h — example error enum
typedef enum {
    DHT11_OK            = 0,
    DHT11_ERR_TIMEOUT   = 1,   // bus no response
    DHT11_ERR_CHECKSUM  = 2,   // checksum mismatch
} dht11_err_t;

// ds18b20.h
typedef enum {
    DS18B20_OK  = 0,
    DS18B20_ERR = 1,
} ds18b20_err_t;

// fingerprint.h
typedef enum { FP_OK, FP_ERR, ... } fp_err_t;
```

**Rule**: Every driver that can fail must define a `module_err_t` enum with `MODULE_OK = 0`.

---

## Error Handling Patterns

### Pattern 1: Retain Last Value on Failure (Sensor Reads)

For sensor reads that may intermittently fail, keep the previous value:

```c
// CORRECT — Scheduler.c: Task_EspReport()
float t = s_temp, h = s_humi;
if (dht11_read(&t, &h) == DHT11_OK) {
    s_temp = t;
    s_humi = h;
}
// On failure: s_temp/s_humi unchanged, report continues with last good value
```

### Pattern 2: Check Return Code, Handle Non-Fatal Errors

```c
// fingerprint.c task — Scheduler.c: Task_Fingerprint()
fp_err_t r = fp_enroll_tick();
if (r == FP_OK) {
    g_cmd_dirty = true;              // enroll complete, report
} else if (r != (fp_err_t)PS_NO_FINGER) {
    g_cmd_dirty = true;              // enroll failed, report failure state
}
// PS_NO_FINGER = waiting for finger press, NOT an error — no action needed
```

### Pattern 3: ISR Ring Buffer Overflow Protection

In interrupt callbacks, silently drop data on buffer full rather than crashing:

```c
// uart_esp.c — uart_esp_callback()
uint32_t next = (rx_head + 1) % RX_BUF;
if (next != rx_tail) {           // only write if buffer has space
    rx_buf[rx_head] = (uint8_t)p_args->data;
    rx_head = next;
}
// If full: byte is dropped silently (embedded convention)
```

### Pattern 4: Polling Timeout Instead of Blocking Forever

When waiting for hardware, use a counter loop instead of `while(1)`:

```c
// uart_esp.c — uart_send()
for (uint32_t i = 0; i < 300000 && !tx_done; i++) { __NOP(); }
// Times out after ~300k NOPs; no return value — caller continues regardless
```

---

## What NOT to Do

- ❌ Do NOT use `assert()` or `while(1)` error traps in production driver code
- ❌ Do NOT ignore the return value of sensor reads and overwrite cached values with garbage
- ❌ Do NOT use `errno` or `perror()` — there is no OS
- ❌ Do NOT allocate memory for error objects — no heap in embedded
- ❌ Do NOT call `printf` / `my_printf` in ISR context

---

## Reporting Errors to Cloud

There is no error channel to cloud. Device state (including failure indicators like `fp_enroll_step`)
is reported via `uart_esp_report_all()`. The cloud infers failure from state values.

```c
// Report enrollment progress/failure via g_cmd_dirty mechanism
g_fp_enroll_step = 0;   // reset on failure
g_cmd_dirty = true;     // scheduler will call do_report()
```
