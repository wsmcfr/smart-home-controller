# Interrupt & Callback Hook Guidelines (Embedded)

> In this project, "hooks" are ISR callbacks and SysTick tick functions —
> the recurring handlers that drive time-critical hardware behavior.

---

## Overview

There are two types of hooks in this firmware:

| Hook Type | Registration | Called By | Examples |
|-----------|-------------|-----------|---------|
| SysTick tick functions | Called in `SysTick_Handler` | ARM SysTick (1ms) | `servo_tick()`, `fan_tick()`, `curtain_tick()` |
| FSP UART callbacks | Registered in FSP config (name in `configuration.xml`) | UART DMA/interrupt | `uart_esp_callback()`, fingerprint callback |

---

## SysTick Tick Hook Pattern

Tick functions are called every 1ms from `SysTick_Handler` in `hal_entry.c`:

```c
// hal_entry.c — SysTick_Handler
void SysTick_Handler(void)
{
    g_tick_ms++;
    servo_tick();    // software PWM: toggle servo signal pins
    curtain_tick();  // auto-stop countdown
    fan_tick();      // software PWM: fan enable pin
}
```

### Rules for Tick Functions

1. **Must complete in < 5µs** — SysTick is every 1ms; tick functions must not block
2. **Only GPIO writes and counter decrements** — no UART, no I2C, no sensor reads
3. **Use only static local variables** — no heap allocation
4. **Must be declared in the driver's `.h`** and called explicitly from `SysTick_Handler`

```c
// CORRECT tick function pattern (servo.c)
void servo_tick(void) {
    s_pwm_cnt++;
    if (s_pwm_cnt >= SERVO_PERIOD) s_pwm_cnt = 0;
    // Toggle door pin
    R_IOPORT_PinWrite(&g_ioport_ctrl, SERVO_DOOR_PIN,
        s_pwm_cnt < s_door_pulse ? BSP_IO_LEVEL_HIGH : BSP_IO_LEVEL_LOW);
    // Toggle window pin
    R_IOPORT_PinWrite(&g_ioport_ctrl, SERVO_WINDOW_PIN,
        s_pwm_cnt < s_window_pulse ? BSP_IO_LEVEL_HIGH : BSP_IO_LEVEL_LOW);
}
```

---

## FSP UART Callback Pattern

Callbacks are registered by name in FSP Smart Configurator.
The callback name must match exactly what is in `configuration.xml`.

```c
// uart_esp.c — ISR callback (called by FSP UART driver on each byte)
void uart_esp_callback(uart_callback_args_t *p_args)
{
    if (p_args->event == UART_EVENT_RX_CHAR) {
        // Write to ring buffer — the ONLY thing an RX callback should do
        uint32_t next = (rx_head + 1) % RX_BUF;
        if (next != rx_tail) {
            rx_buf[rx_head] = (uint8_t)p_args->data;
            rx_head = next;
        }
    } else if (p_args->event == UART_EVENT_TX_COMPLETE) {
        tx_done = true;   // signal to uart_send() that TX finished
    }
}
```

### Rules for UART Callbacks

1. **RX callback: only write to ring buffer** — parsing happens in the task (`uart_esp_process`)
2. **TX callback: only set `tx_done = true`** — no other logic
3. **Never call `uart_send()` or `my_printf()` from a callback**
4. **All callback-shared variables must be `volatile`**:
   ```c
   static volatile uint8_t  rx_buf[RX_BUF];
   static volatile uint32_t rx_head = 0, rx_tail = 0;
   static volatile bool     tx_done = false;
   ```

---

## Adding a New Tick Hook

1. Add `void new_module_tick(void);` to `User/App/new_module.h`
2. Implement in `new_module.c` (keep it minimal)
3. Add `new_module_tick();` to `SysTick_Handler` in `hal_entry.c`

---

## Common Mistakes

- ❌ Calling `dht11_read()` or `ds18b20_read()` from a tick function (blocking!)
- ❌ Parsing JSON in a UART callback (complex logic in ISR)
- ❌ Forgetting `volatile` on variables written in callback and read in tasks
- ❌ Adding new tick functions without keeping them < 5µs
