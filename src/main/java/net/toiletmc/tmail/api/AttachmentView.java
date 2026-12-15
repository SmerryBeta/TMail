package net.toiletmc.tmail.api;

public final class AttachmentView {
    private final String material;
    private final int amount;
    private final String displayName;

    public AttachmentView(String material, int amount, String displayName) {
        this.material = material;
        this.amount = amount;
        this.displayName = displayName;
    }

    public String material() {
        return material;
    }

    public int amount() {
        return amount;
    }

    public String displayName() {
        return displayName;
    }
}
