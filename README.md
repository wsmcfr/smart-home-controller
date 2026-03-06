# 智能家居控制系统 Smart Home Controller

> 基于 Renesas RA6M5 + ESP8266 + 华为云 IoTDA + Android App 的全栈智能家居解决方案

## 目录

- [系统架构](#系统架构)
- [硬件清单](#硬件清单)
- [快速开始](#快速开始)
  - [RA6M5 固件](#ra6m5-固件)
  - [ESP8266 网关固件](#esp8266-网关固件)
  - [华为云 IoTDA 配置](#华为云-iotda-配置)
  - [Android App](#android-app)
- [项目结构](#项目结构)
- [功能模块](#功能模块)
- [通信协议](#通信协议)
- [华为云设备属性与命令](#华为云设备属性与命令)
- [场景模式](#场景模式)
- [注意事项](#注意事项)

---

## 系统架构

```
┌─────────────────────────────────────────────────────────────┐
│                      华为云 IoTDA                            │
│              (设备影子 · 命令下发 · REST API)                 │
└──────────────────────┬──────────────────┬───────────────────┘
                       │ MQTT             │ REST API (轮询)
                       ▼                  ▼
             ┌─────────────────┐   ┌──────────────────┐
             │  ESP8266 网关   │   │   Android App     │
             │ (MQTT ↔ UART)  │   │ (Kotlin + Compose)│
             └────────┬────────┘   └──────────────────┘
                      │ UART (115200 baud, JSON)
                      ▼
             ┌─────────────────┐
             │  RA6M5 主控板   │
             │  (Renesas FSP)  │
             └────────┬────────┘
                      │ GPIO / I2C / 单总线 / PWM
          ┌───────────┼───────────────────────────┐
          ▼           ▼           ▼               ▼
     继电器×4      WS2812B      DHT11 / DS18B20  指纹模块
     (灯/热水器   (RGB灯带)    (温湿度/水温传感器)  (门禁)
      /窗/门)
```

**数据流向：**
1. **上行**：RA6M5 采集传感器数据 → JSON via UART → ESP8266 → MQTT 发布到华为云
2. **下行**：App 点击控制 → REST API 发命令到华为云 → MQTT 推送到 ESP8266 → UART JSON → RA6M5 执行
3. **状态同步**：App 每 2 秒轮询设备影子，5 秒宽限期内优先显示本地乐观值

---

## 硬件清单

| 编号 | 模块 | 说明 |
|------|------|------|
| 1 | Renesas RA6M5 开发板 | 主控，运行裸机固件 (Keil MDK 5 + FSP) |
| 2 | ESP8266 模组 | WiFi + MQTT 网关，连接华为云 |
| 3 | WS2812B RGB 灯带 | 客厅智能灯光 |
| 4 | DHT11 | 室内温湿度传感器 |
| 5 | DS18B20 | 热水器水温传感器 |
| 6 | 继电器模块 ×4 | 控制：客厅灯/热水器/窗户/入户门 |
| 7 | 舵机 ×2 | 窗帘开合控制 |
| 8 | L298N 驱动板 | 客厅风扇（PWM调速） |
| 9 | 光学指纹模块 | 门禁录入与识别 |
| 10 | 有源蜂鸣器 | 指纹识别失败报警 |
| 11 | 雨滴传感器 | 检测降雨，自动关窗 |

---

## 快速开始

### RA6M5 固件

**环境要求：**
- Keil MDK 5.38+
- Renesas FSP 5.x
- Keil CMSIS-Pack: Renesas.RA_DFP

**步骤：**
1. 打开 `0301_mdk_demo.uvprojx`
2. 根据实际接线检查并修改 `User/App/` 各驱动的引脚定义（头文件 `#define XXX_PIN`）
3. 编译并通过 J-Link 烧录到 RA6M5

**关键引脚（默认配置）：**

| 功能 | 引脚 |
|------|------|
| UART3 TX → ESP8266 | P408 |
| UART3 RX ← ESP8266 | P409 |
| WS2812B 数据线 | P506 |
| DHT11 数据线 | P505 |
| DS18B20 数据线 | P507 |
| 蜂鸣器 | P404 |
| 继电器1 (LED灯) | 参见 relay.h |
| 继电器2 (热水器) | 参见 relay.h |
| 继电器3 (窗户) | 参见 relay.h |
| 继电器4 (门) | 参见 relay.h |
| 风扇 PWM (L298N) | 参见 fan.h |
| 窗帘舵机 | 参见 curtain.h |

---

### ESP8266 网关固件

**环境要求：**
- Arduino IDE 2.x
- ESP8266 Arduino 核心库（Board Manager 安装 `esp8266`）
- 无需额外库（使用内置 `bearssl` 做 HMAC-SHA256）

**步骤：**

1. 打开 `esp8266/esp8266_fw.ino`
2. 修改顶部配置区：

```cpp
/* =========== 配置区 =========== */
#define WIFI_SSID      "你的WiFi名称"
#define WIFI_PASS      "你的WiFi密码"

#define DEVICE_ID      "华为云设备ID"
#define DEVICE_SECRET  "华为云设备密钥"

#define BROKER_HOST    "你的IoTDA接入地址"
#define BROKER_PORT    1883
```

3. 选择开发板：`Generic ESP8266 Module` 或 `NodeMCU 1.0`
4. 波特率选 115200，编译并烧录
5. 打开串口监视器（115200），正常启动后可看到 MQTT 连接成功日志

> ⚠️ **安全提示**：请勿将包含真实凭证的 `esp8266_fw.ino` 提交到公开代码仓库！
> 建议：将配置项提取到独立的 `config.h` 文件并加入 `.gitignore`

---

### 华为云 IoTDA 配置

**注册设备流程：**
1. 登录[华为云控制台](https://console.huaweicloud.com/)，进入 **IoT 物联网 → 设备接入**
2. 创建产品，选择 **MQTT** 协议，数据格式选 **JSON**
3. 在产品模型中添加服务（ServiceId = `SmartHome`），参照下方属性与命令表配置
4. 注册设备，记录 **设备ID** 和 **设备密钥**

**API 访问配置（App 需要）：**
1. 在 IAM 中创建用户，获取 **AK/SK**
2. 在项目设置中记录 **项目ID**（Project ID）

---

### Android App

**环境要求：**
- Android Studio Hedgehog+
- JDK 17
- Android SDK API 31+

**步骤：**
1. 用 Android Studio 打开 `android/` 目录
2. 等待 Gradle 同步完成
3. 运行 App 后，进入 **设置** 页面填写：
   - IoT 接入地址（如 `cn-north-4`）
   - 设备 ID
   - AK（Access Key）
   - SK（Secret Key）
   - IAM 账号名
   - 项目 ID
4. 点击"连接"，状态栏变绿即表示连接成功

---

## 项目结构

```
0301_mdk_demo/
├── User/                          # RA6M5 应用层代码
│   ├── Scheduler.c/h              # 协作式任务调度器（主循环）
│   └── App/                       # 外设驱动模块
│       ├── uart_esp.c/h           # ESP8266 通信（JSON 收发）
│       ├── ws2812b.c/h            # WS2812B RGB 灯带驱动
│       ├── dht11.c/h              # DHT11 温湿度传感器
│       ├── ds18b20.c/h            # DS18B20 单总线水温传感器
│       ├── relay.c/h              # 继电器控制（灯/热水器/窗/门）
│       ├── fan.c/h                # L298N 风扇 PWM 调速
│       ├── servo.c/h              # 舵机（窗帘控制）
│       ├── fingerprint.c/h        # 光学指纹模块驱动
│       ├── rain_sensor.c/h        # 雨滴传感器
│       └── buzzer.c/h             # 有源蜂鸣器（失败报警）
├── ra/                            # Renesas FSP 库（勿修改）
├── ra_gen/                        # FSP 生成代码（勿修改）
├── esp8266/
│   └── esp8266_fw.ino             # ESP8266 MQTT 网关 Arduino 草图
├── android/                       # Android App 源码
│   └── app/src/main/java/com/smarthome/
│       ├── MainActivity.kt        # 主 Activity + 导航
│       ├── data/
│       │   ├── model/             # 数据模型（DeviceState, SceneMode 等）
│       │   ├── repository/        # HomeRepository（状态管理 + API 调用）
│       │   ├── api/               # Retrofit API 接口（华为云 REST）
│       │   └── mqtt/              # MQTT 连接状态定义
│       ├── viewmodel/             # ViewModel 层（各房间控制逻辑）
│       └── ui/
│           ├── screens/           # Compose 屏幕（仪表盘/客厅/卧室/浴室/安防/场景/设置）
│           ├── components/        # 公共组件（GaugeChart, GlowCard, AnimatedToggle）
│           └── theme/             # Material3 主题配色
├── .trellis/                      # AI 辅助开发工作区（可忽略）
└── README.md                      # 本文档
```

---

## 功能模块

### 客厅
| 功能 | 说明 |
|------|------|
| WS2812B 灯带 | 5种模式：日常暖白/夜间蓝光/观影红光/派对彩光/关闭 |
| 亮度调节 | 0-100% 滑动条控制 |
| 风扇 PWM | 3档调速（低/中/高），0档关闭 |
| 窗帘舵机 | 开/关两态控制 |

### 卧室
| 功能 | 说明 |
|------|------|
| 空调/风扇 | 开关 + 3档调速 |
| 加湿器 | 开关控制 |
| 温度显示 | DHT11 实时室温 |
| 湿度显示 | DHT11 实时湿度 |
| 自动逻辑 | 室温 >25°C 时提示自动开启空调；湿度 <70% 时提示自动开启加湿器 |

### 浴室
| 功能 | 说明 |
|------|------|
| 热水器 | 开关 + 目标温度设置（30-75°C） |
| 水温监控 | DS18B20 实时水温 + 仪表盘显示 |
| 水温超限 | 到达目标温度自动断电 |
| 窗户控制 | 继电器控制窗户开关 |
| 雨水检测 | 降雨时自动关窗并提示 |

### 门禁安防
| 功能 | 说明 |
|------|------|
| 指纹识别 | 匹配成功自动开门，5秒后自动关门 |
| 指纹录入 | App 远程触发录入流程（最多10枚） |
| 识别失败 | 蜂鸣器报警 300ms |
| 远程开关门 | App 手动控制继电器 |
| 开门记录 | 最近10条操作日志 |

### 场景模式
| 场景 | 图标 | 执行动作 |
|------|------|---------|
| 回家模式 | 🏠 | 开客厅灯(暖白) + 开空调 + 解锁入户门 + 展开窗帘 |
| 离家模式 | 🚪 | 关所有灯 + 关空调 + 锁门 + 收帘关窗 |
| 睡眠模式 | 🌙 | 夜间蓝光10%亮度 + 关门 |
| 观影模式 | 🎬 | 观影红光灯效 + 开LED灯带 |
| 派对模式 | 🎉 | 彩色律动灯效 + 全亮LED灯带 |

---

## 通信协议

### UART 协议（RA6M5 ↔ ESP8266）

波特率：**115200, 8N1**，使用 `\n` 分隔每条消息。

**上行（RA6M5 → ESP8266 → 云端）：** JSON 属性上报

```json
{"temperature":25.5,"humidity":60,"water_temp":45.2,"heater_temp":45.2,
 "led_on":true,"led_mode":"daily","led_brightness":80,
 "fan_speed":2,"door_state":"open","window_state":"close",
 "curtain_state":"open","heater_on":true,"ac_on":false,
 "humidifier_on":false,"rain_detected":false,
 "fp_enrolling":false,"fp_enroll_step":0}
```

**下行（云端 → ESP8266 → RA6M5）：** 命令转发（原始透传）

ESP8266 收到华为云 MQTT 命令后，将命令名和参数拼接为字符串发给 RA6M5，例如：
```
SetLED switch=on
SetLEDMode mode=daily
SetFan speed=2
SetScene name=home
```

---

## 华为云设备属性与命令

### 服务ID：`SmartHome`

#### 上报属性（Properties）

| 属性名 | 类型 | 说明 |
|--------|------|------|
| `temperature` | float | 室内温度 (°C) |
| `humidity` | float | 室内湿度 (%) |
| `water_temp` | float | 热水器水温 (°C) |
| `heater_temp` | float | 热水器实时温度 (°C) |
| `led_on` | bool | 客厅灯是否开启 |
| `led_mode` | string | 灯光模式: `daily`/`night`/`movie`/`party`/`off` |
| `led_brightness` | int | 亮度 0-100 |
| `fan_speed` | int | 风扇档位 0=关/1=低/2=中/3=高 |
| `door_state` | string | 门状态: `open`/`close` |
| `window_state` | string | 窗状态: `open`/`close` |
| `curtain_state` | string | 窗帘状态: `open`/`close` |
| `heater_on` | bool | 热水器是否开启 |
| `ac_on` | bool | 空调/风扇是否开启 |
| `humidifier_on` | bool | 加湿器是否开启 |
| `rain_detected` | bool | 是否检测到降雨 |
| `fp_enrolling` | bool | 是否正在录入指纹 |
| `fp_enroll_step` | int | 录入步骤 (0-4) |

#### 命令（Commands）

| 命令名 | 参数 | 说明 |
|--------|------|------|
| `SetLED` | `switch`: `"on"`/`"off"` | 开关客厅灯 |
| `SetLEDMode` | `mode`: `"daily"`/`"night"`/`"movie"`/`"party"`/`"off"` | 设置灯光模式 |
| `SetBrightness` | `value`: 0-100 | 设置亮度 |
| `SetColor` | `r`,`g`,`b`: 0-255 | 自定义颜色（仅彩光模式有效）|
| `SetFan` | `speed`: 0-3 | 设置风扇档位（0=关）|
| `SetHeater` | `switch`: `"on"`/`"off"`, `target_temp`: float | 热水器开关及目标温度 |
| `SetWindow` | `state`: `"open"`/`"close"` | 控制窗户 |
| `SetCurtain` | `state`: `"open"`/`"close"` | 控制窗帘 |
| `SetAC` | `switch`: `"on"`/`"off"`, `speed`: 1-3 | 空调开关及风速 |
| `SetHumidifier` | `switch`: `"on"`/`"off"` | 加湿器开关 |
| `SetDoor` | `state`: `"open"`/`"close"` | 控制入户门 |
| `SetScene` | `name`: `"home"`/`"away"`/`"sleep"`/`"movie"`/`"party"` | 激活场景 |
| `EnrollFP` | `id`: 0-9 | 触发指纹录入 |

---

## 场景模式

场景激活时，固件同时执行多条控制命令：

| 场景值 | 执行动作 |
|--------|---------|
| `home` | 客厅灯开(暖白80%) · 空调低速开 · 开门 · 展帘 |
| `away` | 全部灯关 · 空调关 · 锁门 · 收帘并关窗 |
| `sleep` | 夜间蓝光10%亮度 · 关门 |
| `movie` | 观影红光 · LED灯带开 |
| `party` | 彩色律动 · LED灯带全亮 |

---

## 注意事项

1. **凭证安全**：`esp8266_fw.ino` 中的 WiFi 密码和设备密钥请勿提交到公开仓库，建议提取为 `config.h` 并加入 `.gitignore`。

2. **编译依赖**：RA6M5 固件使用 Renesas FSP 生成的 `ra_gen/` 代码，不同工程配置下 `ra_gen/` 内容不同，直接复制源文件可能无法编译。请在 FSP Configurator 中重新生成。

3. **雨滴传感器**：检测到降雨时，固件会自动关窗（`window_open = 0`）并向云端上报，不可通过 App 在降雨期间强制开窗（固件逻辑会覆盖）。

4. **指纹录入**：每次上电后需重新录入指纹（非持久化存储）。实际项目中建议将指纹数据存储在 Flash 中。

5. **热水器保护**：水温达到目标温度后固件自动断电，无需 App 干预。

---

## 开发环境

| 层 | 工具 | 版本 |
|----|------|------|
| RA6M5 固件 | Keil MDK | 5.38+ |
| RA6M5 固件 | Renesas FSP | 5.x |
| ESP8266 固件 | Arduino IDE | 2.x |
| Android App | Android Studio | Hedgehog+ |
| Android App | Kotlin | 1.9+ |
| Android App | Jetpack Compose | BOM 2024.x |
| 云平台 | 华为云 IoTDA | - |

---

*本项目为嵌入式课程综合设计作品。*
