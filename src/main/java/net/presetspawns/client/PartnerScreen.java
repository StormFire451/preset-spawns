package net.presetspawns.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import net.presetspawns.network.OpenMenuPayload;
import net.presetspawns.network.SendInvitePayload;

/** Partner picker: one button per player you could partner with, plus "Go solo". */
public class PartnerScreen extends Screen {
    private static final int PER_PAGE = 6;
    private final OpenMenuPayload data;
    private int page;

    public PartnerScreen(OpenMenuPayload data) {
        super(Component.literal("Pick a partner"));
        this.data = data;
    }

    @Override
    protected void init() {
        clearWidgets();
        int w = 220, x = (width - w) / 2, y = 62;
        int pages = Math.max(1, (data.entries().size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);

        int start = page * PER_PAGE;
        for (int i = start; i < Math.min(start + PER_PAGE, data.entries().size()); i++) {
            OpenMenuPayload.Entry e = data.entries().get(i);
            String label = e.name() + "  (" + e.size() + "/" + e.max() + ")" + (e.youMove() ? "  - join their spawn" : "  - they join you");
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                PacketDistributor.sendToServer(new SendInvitePayload(e.id()));
                onClose();
            }).bounds(x, y, w, 20).build());
            y += 24;
        }

        int by = height - 36;
        if (pages > 1) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> { page = (page + pages - 1) % pages; init(); })
                    .bounds(x, by - 24, 20, 20).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> { page = (page + 1) % pages; init(); })
                    .bounds(x + w - 20, by - 24, 20, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Go solo for now"), b -> onClose()).bounds(x, by, w, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 16, 0xFFFFFF);
        String sub = data.minutesLeft() < 0 ? "You can join another player's spawn, or they can join yours."
                : data.minutesLeft() > 0 ? "You have " + data.minutesLeft() + " min left to join another player's spawn."
                : "Players listed can move to your spawn.";
        g.drawCenteredString(font, sub, width / 2, 30, 0xAAAAAA);
        g.drawCenteredString(font, "They get an invite; you can reopen this with /partner menu.", width / 2, 42, 0x777777);
        if (data.entries().isEmpty())
            g.drawCenteredString(font, "Nobody available right now.", width / 2, 80, 0xFF8888);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
