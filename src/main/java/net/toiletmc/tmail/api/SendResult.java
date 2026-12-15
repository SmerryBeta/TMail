package net.toiletmc.tmail.api;

public final class SendResult {
    private final boolean success;
    private final String message;
    private final int count;
    private final long mailId;

    public SendResult(boolean success, String message, int count, long mailId) {
        this.success = success;
        this.message = message;
        this.count = count;
        this.mailId = mailId;
    }

    public static SendResult ok(String message, int count, long mailId) {
        return new SendResult(true, message, count, mailId);
    }

    public static SendResult fail(String message) {
        return new SendResult(false, message, 0, -1);
    }

    public boolean success() {
        return success;
    }

    public String message() {
        return message;
    }

    public int count() {
        return count;
    }

    public long mailId() {
        return mailId;
    }
}
