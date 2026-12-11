package net.tmail.command;

import java.util.ArrayList;
import java.util.List;

public final class HelpCatalog {
    public record Entry(String usage, String description, String permission) {
    }

    public List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        entries.add(new Entry("/tmail", "打开邮箱主菜单", "tmail.use"));
        entries.add(new Entry("/tmail draft", "打开自己的草稿", "tmail.draft"));
        entries.add(new Entry("/tmail inbox [all|unread] [页码]", "查看收件箱", "tmail.inbox"));
        entries.add(new Entry("/tmail sent [页码]", "查看已发送", "tmail.sent"));
        entries.add(new Entry("/tmail send <玩家> <内容>", "发送文字邮件", "tmail.send"));
        entries.add(new Entry("/tmail read <编号>", "阅读邮件", "tmail.read"));
        entries.add(new Entry("/tmail claim <编号>", "领取附件", "tmail.claim"));
        entries.add(new Entry("/tmail claimall", "领取全部可领附件", "tmail.claim"));
        entries.add(new Entry("/tmail readall", "全部标为已读", "tmail.read"));
        entries.add(new Entry("/tmail delete <编号>", "删除邮件", "tmail.delete"));
        entries.add(new Entry("/tmail reply <编号> <内容>", "回复邮件", "tmail.reply"));
        entries.add(new Entry("/tmail search <名称>", "按名称搜索收件人", "tmail.search"));
        entries.add(new Entry("/tmail unread", "查看未读数量", "tmail.unread"));
        entries.add(new Entry("/tmail admin send <玩家> [--from <署名>] <内容>", "发送系统邮件", "tmail.admin.send"));
        entries.add(new Entry("/tmail admin sendall [--from <署名>] <内容>", "向全服发送系统邮件", "tmail.admin.sendall"));
        entries.add(new Entry("/tmail admin inbox <玩家> [all|unread]", "查看指定玩家的收件箱", "tmail.admin.inspect"));
        entries.add(new Entry("/tmail admin outbox <玩家>", "查看指定玩家的发件箱", "tmail.admin.inspect"));
        entries.add(new Entry("/tmail admin outbox server", "查看系统发件箱", "tmail.admin.inspect"));
        entries.add(new Entry("/tmail admin draft <玩家>", "打开指定在线玩家的草稿", "tmail.admin.inspect"));
        entries.add(new Entry("/tmail admin check <玩家>", "检查在线玩家的未读邮件", "tmail.admin.check"));
        entries.add(new Entry("/tmail admin save <模板名>", "把当前草稿保存为模板", "tmail.admin.template"));
        entries.add(new Entry("/tmail admin template <模板名> <对象> [变量=值...]", "按模板发送", "tmail.admin.template"));
        entries.add(new Entry("/tmail admin players <对象>", "预览群发对象", "tmail.admin.sendall"));
        entries.add(new Entry("/tmail admin timed", "查看定时发送任务", "tmail.admin.schedule"));
        entries.add(new Entry("/tmail admin cancel <任务编号>", "取消定时发送", "tmail.admin.schedule"));
        entries.add(new Entry("/tmail admin reload", "重载配置", "tmail.admin.reload"));
        entries.add(new Entry("/tmail help [页码]", "显示帮助", "tmail.help"));
        return entries;
    }
}
