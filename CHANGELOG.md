# Changelog

## 1.0.0-dev — 2026-12-15

开发阶段破坏性精简（按 Notion 评论对齐），**未进生产**。测试服建议覆盖配置并重建 `tmail.db`。

### 破坏性变更
- Java 包名改为 `net.toiletmc.tmail`（原 `net.tmail`）
- 移除：邮件图标选择、回复（命令/UI）、收件人搜索、附件黑名单、附件过期、草稿自动过期、主菜单独立枢纽
- `/tmail admin check` 只向管理员回显未读数，不再向目标玩家推送提醒
- 配置删除键：`draft-hours`、`attachment-expire-days`、`attachment-blacklist`、`icons`、`mailbox-capacity`
- 权限删除：`tmail.reply`、`tmail.search`、`tmail.admin.bypass.outdate`；新增 `tmail.plus`

### 新行为
- 单一 54 格邮箱：底栏切换收件箱 / 发件箱 / 草稿
- 收件过滤器循环：全部 → 未读 → 已读（默认全部）
- 邮箱容量按未领附件物品件数计：`mailbox-capacity-items` / `mailbox-capacity-plus`（`tmail.plus`）
- 背包放不下附件时弹出确认；确认后多余附件掉落并清空邮件附件
- 草稿永不过期，仅手动重置
- 书与笔：点「完成」保存正文并回草稿；ESC 放弃后下一次视角/移动会收回临时书并重开草稿（原版 ESC 不向服务端发包）
- 正版标识按 UUID 现算展示；收件人列表为最近发件人并按最后上线排序

### 测试
- Paper 26.3 本地服 + Fabric 26.3 双客户端（SmerryBeta / ZMBT）mcpfabric 桥接
- `run-tmail-slim.py`：17 项关键流程通过
