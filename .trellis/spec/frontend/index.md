# Application Layer Guidelines (Scheduler + Task Logic)

> **Project**: Smart Home Controller — Renesas RA6M5 + Keil MDK
> **"Frontend"** = Application/scheduler layer (`User/Scheduler.c`)
> This is NOT a web frontend. The "UI" is the Huawei Cloud app communicating via ESP8266.

---

## Overview

This directory documents conventions for the application layer: task scheduling, auto-control
logic, state management, and the ISR hook callbacks.

---

## Guidelines Index

| Guide | Description | Status |
|-------|-------------|--------|
| [Directory Structure](./directory-structure.md) | Scheduler layout, task table, layer boundaries | ✅ Done |
| [Component Guidelines](./component-guidelines.md) | Task structure, driver module patterns, ISR-task split | ✅ Done |
| [Hook Guidelines](./hook-guidelines.md) | SysTick tick functions, FSP UART callbacks | ✅ Done |
| [State Management](./state-management.md) | g_cmd, dirty flag, manual-lock pattern, volatile rules | ✅ Done |
| [Quality Guidelines](./quality-guidelines.md) | Forbidden patterns, task period guidelines, review checklist | ✅ Done |
| [Type Safety](./type-safety.md) | stdint.h types, enum return codes, volatile, cast rules | ✅ Done |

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
