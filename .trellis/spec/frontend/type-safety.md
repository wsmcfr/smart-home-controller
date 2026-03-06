# Type Safety Guidelines (Embedded C, RA6M5 Firmware)

> This project uses C99 with FSP (Flexible Software Package) for Renesas RA.
> "Type safety" in this context means proper use of stdint.h types, enums, and
> avoiding implicit conversions that cause bugs on 32-bit ARM.

---

## Standard Integer Types (Always Use These)

Use `stdint.h` types everywhere. Never use bare `int`, `long`, `short` for hardware registers.

| Use | Type | Instead of |
|-----|------|-----------|
| 8-bit value | `uint8_t` / `int8_t` | `unsigned char` / `char` |
| 16-bit value | `uint16_t` / `int16_t` | `unsigned short` |
| 32-bit value | `uint32_t` / `int32_t` | `unsigned int` / `long` |
| Boolean flag | `bool` (from `stdbool.h`) | `int` |
| GPIO pin | `bsp_io_port_pin_t` | `uint32_t` |
| GPIO level | `bsp_io_level_t` | `int` |

All these are included via `System.h` → `hal_data.h` + `<stdint.h>` + `<stdbool.h>`.

---

## Enum Return Codes

Every driver function that can fail must return a typed error enum, not a raw `int`:

```c
// CORRECT — dht11.h
typedef enum {
    DHT11_OK            = 0,
    DHT11_ERR_TIMEOUT   = 1,
    DHT11_ERR_CHECKSUM  = 2,
} dht11_err_t;

dht11_err_t dht11_read(float *temp, float *humi);

// Usage
if (dht11_read(&t, &h) == DHT11_OK) { ... }

// WRONG — do not use int
int dht11_read(float *temp, float *humi);  // unclear what return values mean
```

---

## Struct Types for Complex Data

Use `typedef struct` for multi-field data passed between modules:

```c
// uart_esp.h — device command state
typedef struct {
    uint8_t  led_on;
    uint8_t  led_brightness;
    char     led_mode[16];
    uint8_t  fan_speed;
    ...
} DeviceCmd_t;

// Scheduler.h — task control block
typedef struct {
    void (*task)(void);
    uint32_t current_time;
    uint32_t last_time;
} task_t;
```

---

## Numeric Literal Type Suffixes

Always use type suffixes on numeric constants to prevent implicit widening issues:

```c
// CORRECT
#define DOOR_AUTO_CLOSE_TICKS  100U    // unsigned
#define SERVO_PERIOD           20U     // unsigned
SysTick_Config(SystemCoreClock / 1000U);

// Float constants
static float s_temp = 25.0f;          // float, not double
if (s_temp > 25.0f) { ... }
```

---

## Cast Rules

| Situation | Rule | Example |
|-----------|------|---------|
| `int` → `uint8_t` from `atoi` | Explicit cast | `(uint8_t)atoi(p)` |
| `float` → `double` in `snprintf` | Always cast | `(double)my_float` |
| `atof` result | Cast to float | `(float)atof(p)` |
| `enum` comparison | Cast if mixing types | `(fp_err_t)PS_NO_FINGER` |

---

## Volatile Rules

Variables shared between ISR and task context MUST be `volatile`:

```c
// hal_entry.c / System.h
extern volatile uint32_t g_tick_ms;

// uart_esp.c
static volatile uint8_t  rx_buf[RX_BUF];
static volatile uint32_t rx_head = 0, rx_tail = 0;
static volatile bool     tx_done = false;

// fingerprint.c (state updated in task, read in report)
volatile bool    g_fp_enrolling   = false;
volatile uint8_t g_fp_enroll_step = 0;
```

---

## Forbidden Patterns

- ❌ `int` as boolean — use `bool` from `stdbool.h`
- ❌ Raw `char` for GPIO levels — use `bsp_io_level_t`
- ❌ `float` directly in `snprintf` without `(double)` cast
- ❌ Comparing enum values from different types without explicit cast
- ❌ Non-`volatile` variables written in ISR and read in task
