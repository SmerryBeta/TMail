# TMail

TMail 是面向 Paper 26.3 的邮箱插件。玩家可以给曾经进服的玩家发送带标题、正文、图标和物品附件的邮件。

## 安装

1. 使用 Java 25 运行 Paper 26.3。
2. 将 `TMail-1.0.0.jar` 放入服务器的 `plugins` 目录。
3. 启动服务器。数据保存在 `plugins/TMail/tmail.db`，配置会写到 `plugins/TMail/`。

## 命令

主命令是 `/tmail`，别名 `/mail`。

| 命令 | 说明 |
| --- | --- |
| `/tmail` | 打开主菜单 |
| `/tmail draft` | 打开自己的草稿 |
| `/tmail inbox [all\|unread] [页码]` | 查看收件箱，默认未读 |
| `/tmail sent [页码]` | 查看已发送 |
| `/tmail send <玩家> <内容>` | 发送纯文字邮件 |
| `/tmail read <编号>` | 阅读邮件 |
| `/tmail claim <编号>` | 领取一封邮件的附件 |
| `/tmail claimall` | 领取全部可领附件 |
| `/tmail readall` | 将收件箱全部标为已读 |
| `/tmail delete <编号>` | 删除邮件 |
| `/tmail reply <编号> <内容>` | 回复邮件 |
| `/tmail search <名称>` | 按名称搜索收件人 |
| `/tmail unread` | 查看未读数量 |
| `/tmail admin send <玩家> [--from <署名>] <内容>` | 以指定署名发送系统邮件 |
| `/tmail admin sendall [--from <署名>] <内容>` | 以指定署名向全服发送系统邮件 |
| `/tmail admin inbox <玩家> [all\|unread]` | 查看指定玩家的收件箱 |
| `/tmail admin outbox <玩家>` | 查看指定玩家的发件箱 |
| `/tmail admin outbox server` | 查看系统发件箱 |
| `/tmail admin draft <玩家>` | 打开指定在线玩家的草稿 |
| `/tmail admin check <玩家>` | 检查一名在线玩家的未读邮件 |
| `/tmail admin save <模板名>` | 把当前草稿保存为模板 |
| `/tmail admin template <模板名> <对象> [变量=值...]` | 按模板发送 |
| `/tmail admin players <对象>` | 预览群发对象 |
| `/tmail admin timed` | 查看定时发送任务 |
| `/tmail admin cancel <任务编号>` | 取消定时发送 |
| `/tmail admin reload` | 重载配置 |
| `/tmail help [页码]` | 显示当前有权限使用的命令 |

## 权限组

`tmail.user` 默认所有玩家拥有，包含打开菜单、草稿、收件箱、已发送、阅读、发送、向离线玩家发信、附加物品、领取、删除、回复、搜索、未读数量、提醒和帮助。

`tmail.admin` 默认管理员拥有，包含系统邮件、全服发放、自定义署名、管理附件、查看他人邮箱、模板、定时发送、检查未读、重载，以及忽略冷却、容量和草稿过期。

没有 `tmail.admin.signature` 时，管理员邮件使用服务器身份署名。

## 署名

系统邮件的默认署名来自 `config.yml` 的 `server-signature`，默认显示为「服务器」。管理员可以指定其他署名。署名只改变收件人看到的发件者名称。

以服务器或其他虚拟身份署名的邮件不能回复。署名与已记录玩家名称一致时，回复发给该玩家。系统邮件会出现在系统发件箱中。

## 配置

- `config.yml`：冷却、长度限制、附件槽、容量、草稿时限、附件期限、黑名单、图标、群发排除名单和音效。
- `menus.yml`：箱子界面的标题、尺寸、槽位、材质、名称和说明。
- `messages.yml`：中文提示文本。
- `templates/`：邮件模板。模板支持 `${变量名}`，变量可以设置默认值。

附件只能是物品。没有附件的邮件不会显示附件入口。正文通过书与笔直接编辑，阅读时使用成书预览，都不会把书放进背包。

## API

插件启动后会把 `net.tmail.api.TMailApi` 注册到 Bukkit 服务管理器。其他插件也可以通过 `TMailProvider.get()` 获取接口。

接口可以查询未读数量、读取收件箱和已发送、发送普通邮件、以指定署名发送系统邮件、全服发放、按模板发送、定时发送、标记已读、领取附件和删除邮件。调用结果通过 `CompletableFuture` 返回。

API 发送不检查玩家权限，但仍检查收件人是否存在、是否为已被正版身份取代的离线身份，以及标题、正文和附件是否合法。

发送、接收、阅读、领取、删除、全服发放和附件过期会触发 `net.tmail.event` 中的事件。`MailPreSendEvent`、`MailClaimEvent`、`MailDeleteEvent` 和 `MailBroadcastEvent` 可以取消。

## 测试服

测试服务端目录为 `S:\Minecraft-Server\26.3`。

```powershell
powershell -ExecutionPolicy Bypass -File tools\setup-test-server.ps1
```

启动时使用 JDK 25：

```powershell
cd S:\Minecraft-Server\26.3
& "C:\Users\30724\.jdks\jdk-25\bin\java.exe" -jar paper.jar --nogui
```

测试服监听本机无线网卡地址的 `25567` 端口，并开启仅绑定本机的 RCON。客户端应直连该内网地址，不要连接到其他已保存的服务器。

客户端自动测试脚本为 `tools\run-client-test.ps1`。测试报告写到 `S:\Minecraft-Server\26.3\tmail-test-report.txt`。
