# 关键词通知（LSPosed 模块）

监听微信等应用的通知，命中关键词时用**自定义铃声**大声提醒。

- **不保后台、不做电池优化、不开自启动**：钩子挂在常驻的 system_server 里；
- **杀掉本模块进程也能正常工作**：检测与提醒都在系统进程完成，不需要拉起本模块；
- 可选监听目标应用（默认微信）、规则支持「标题 + 正文」或「仅标题命中」；
- 自定义铃声 / 系统铃声均可，循环、时长、闹钟通道可控；
- 浅色极简 UI + 深色主题，底部四页：通知 / 规则 / 铃声 / 设置。

> 适用场景：手机放一边，只在出现特定关键词（比如你的名字、某个群名）时才被提醒。

---

## 1. 安装与使用

1. 安装 APK；
2. **LSPosed** → 模块 → 启用「关键词通知」→ 作用域勾选 **「系统框架」(android)**；
3. **重启手机**（system_server 需要重启才会加载钩子）；
4. 打开本模块一次：配置规则、选择铃声、选择监听目标应用。

完成第 4 步后，**不需要**再开任何后台权限。

### 为什么不用通知使用权

传统做法依赖 `NotificationListenerService`（通知使用权），OEM 杀进程后就收不到。
本模块改为钩住 `NotificationManagerService`，检测发生在系统进程内部，与本模块进程是否存活无关。

---

## 2. 权限说明（重要）

| 权限 | 用途 | 如何获得 |
| --- | --- | --- |
| LSPosed「系统框架」作用域 | 钩住通知管理 | 用户在 LSPosed 中勾选 |
| `WRITE_SECURE_SETTINGS` | 把配置镜像到 `Settings.Global`，供 system_server 读取 | **应用启动时自动用 root 申请**，无需手动操作 |
| Root（Magisk 等） | ① 申请上面的权限；② 把自定义铃声登记进系统内部媒体库 | 首次运行时 Magisk 弹窗授权一次即可 |

> **关于 Root**：ColorOS/OPPO 等系统会拦截「后台启动其他应用」，导致钩子无法唤醒本模块进程。
> 因此提醒逻辑放在 system_server 内完成；而自定义铃声必须让系统能解析播放，唯一的通路是
> `content://media/internal/...`（与「系统铃声」同一条），所以需要用 root 把音频放进
> `/data/oplus/multimedia/notifications/` 并登记到内部媒体库。

**首次使用**：装好 → 重启 → 打开 App（Magisk 会请求 root）→ 授予后即可一直使用。

---

## 3. 工作原理

```
任意应用发通知
      │
      ▼
system_server · NotificationManagerService.enqueueNotificationInternal   ← LSPosed 钩子
      │  ① 读配置镜像（Settings.Global: wxkw_config_json）
      │  ② 按目标应用过滤 → 提取标题/正文
      │  ③ 规则匹配 + 去重/防抖
      ▼
SysAlert.handle()  （运行在 system_server 的工作线程）
      ├─ KwNotifyStore.add()      历史写入 Settings.Global（公共区，App 可读）
      ├─ 以本模块名义发高优先级通知（渠道 ID 由 App 创建并发布）
      └─ 播放铃声（MediaPlayer / 通知渠道声音）
```

关键点：

- **配置镜像**：本模块进程与 system_server 之间不能直接读写对方数据，
  所以 App 把配置 JSON 写到 `Settings.Global` 的 `wxkw_config_json`，钩子读取它；
- **历史记录**：同样存放在 `Settings.Global` 的 `wxkw_history`，App 只读展示；
- **提醒通知**：由 system_server 以本模块包名发出，因此 ColorOS 的后台启动拦截无从生效；
- **铃声**：App 用 root 把音频登记进内部媒体库，钩子拿到 `content://media/internal/audio/media/<id>` 后
  交给 MediaPlayer（并在没有可用文件时退回通知渠道声音）。

### 为什么需要设置镜像而不是直接读 SharedPreferences

LSPosed 的 `XSharedPreferences` 依赖模块偏好文件对其他进程可见，在部分系统上不可用。
实测本机（Android 17 / ColorOS）读不到，因此改用 `Settings.Global` 这条必经之路。

---

## 4. 界面

顶部分段标签栏（通知 / 规则 / 铃声 / 设置），圆角卡片，浅色为主、可切深色。

- **通知页**：命中徽章 + 时间；右上角设置历史保留条数（默认 100，0 = 不限）。
- **规则页**：圆形序号 + 无底线输入框 + 「仅标题命中」开关 + 删除；右上角保存。
- **铃声页**：忽略大小写 / 静音也用闹钟响 / 铃声循环；选系统铃声、从文件选择、试听、停止当前提醒。
- **设置页**：权限状态（LSPosed 模块 / Root / 通知权限 / 无障碍）、监听目标应用、深色主题、关于。

---

## 5. 编译

环境：JDK 21（`--release 8`）、`aapt`、`zipalign`、`apksigner`。

```bash
./build.sh          # 产物 dist/wx-antirevoke-v1.0.apk
```

流程：`aapt package`（含 `assets/xposed_init`）→ `javac`
（classpath 含 `app/libs/xposed-api-82.jar`）→ `d8` → 回填 dex → `zipalign` → `apksigner`。

---

## 6. 常见问题

**Q：装了没反应？**
确认 LSPosed 里作用域勾选「系统框架」，并**重启手机**；然后看设置页「LSPosed 模块」是否为已激活。

**Q：命中了但没声音？**
1. 确认选的铃声在「铃声页 → 试听」能播；
2. 重新打开一次 App（会重新把铃声登记进内部媒体库）；
3. 查看日志 `[WxKw] channel=… sound=?`：
   - `sound=false` 说明渠道没拿到声音，会自动改用 MediaPlayer 兜底；
   - 两者都失败时会有 `[WxKw] no playable tone`，把日志反馈出来。

**Q：换铃声后旧文件会不会堆积？**
不会。每次准备都会清理上一份缓存（本地副本、`/data/system`、`/data/local/tmp`、
`/data/oplus|/oppo/multimedia/notifications/wxkw_*` 及对应的媒体库记录）。

**Q：要不要开电池优化 / 自启动？**
都不用。检测在 system_server，提醒不需要本模块常驻。

**Q：无障碍（音量键停止）是必须的吗？**
不是。只是额外提供「响铃时按音量键停止」。不开启也不影响提醒与停止按钮。

---

## 7. 免责声明

本项目仅供学习交流与个人使用，请勿用于侵犯他人隐私或违反相关法律法规的场景。
使用本软件产生的一切后果由使用者自行承担。
