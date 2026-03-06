# Driver Layer Guidelines (RA6M5 Embedded Firmware)

> **Project**: Smart Home Controller — Renesas RA6M5 + Keil MDK
> **"Backend"** = HAL entry + peripheral driver layer (`User/App/`)
> Hardware: ESP8266 (WiFi/MQTT), relay×4, servo×2, fan (L298N), WS2812B, DHT11, DS18B20, fingerprint, rain sensor

---

## Overview

This directory documents conventions for the RA6M5 embedded firmware driver layer.
All drivers live in `User/App/`. The FSP library in `ra/` and `ra_gen/` is off-limits.

---

## Guidelines Index

| Guide | Description | Status |
|-------|-------------|--------|
| [Directory Structure](./directory-structure.md) | Project layout, file naming, where to add new code | ✅ Done |
| [Hardware State Guidelines](./database-guidelines.md) | g_cmd struct, variable naming, dirty-flag pattern | ✅ Done |
| [Error Handling](./error-handling.md) | Enum return codes, retain-last-value, ISR safety | ✅ Done |
| [Quality Guidelines](./quality-guidelines.md) | Forbidden patterns, ISR rules, build checklist | ✅ Done |
| [Logging Guidelines](./logging-guidelines.md) | UART JSON reporting, my_printf, trigger policy | ✅ Done |

---

## How to Fill These Guidelines

For each guideline file:

1. Document your project's **actual conventions** (not ideals)
2. Include **code examples** from your codebase
3. List **forbidden patterns** and why
4. Add **common mistakes** your team has made

The goal is to help AI assistants and new team members understand how YOUR project works.

---

**Language**: All documentation should be written in **English**.
