package org.bmp.thaumictracker;

import com.leclowndu93150.thaumaturge.api.capability.KnowledgeAccess;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.pool.AspectPoolAccess;
import com.leclowndu93150.thaumaturge.client.screen.TTTooltips;
import com.leclowndu93150.thaumaturge.client.screen.research.EntryDetailScreen;
import com.leclowndu93150.thaumaturge.content.research.PlayerKnowledge;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.bmp.thaumictracker.mixin.EntryDetailScreenAccessor;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

/** Opt-in integration checks in a disposable development world, excluded from release jars. */
@EventBusSubscriber(modid = ThaumicTracker.ID, value = Dist.CLIENT)
public final class TrackerClientSmoke {
    private static final Identifier ID = Identifier.parse("thaumictracker:tracker_test");
    private static final Identifier SCAN = Identifier.parse("thaumictracker:aspect_scan");
    private static int phase;
    private static int delay = 40;
    private static int ticks;

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("thaumictracker.clientSmoke")) return;
        Minecraft mc = Minecraft.getInstance();
        if (++ticks > 4000) {
            capture(mc, "00-timeout.png");
            throw new AssertionError("Client smoke test timed out at phase " + phase
                    + ", screen=" + (mc.screen == null ? "none" : mc.screen.getClass().getName())
                    + ", overlay=" + (mc.getOverlay() == null ? "none" : mc.getOverlay().getClass().getName()));
        }
        if (delay-- > 0) return;
        if (phase == 0) {
            if (mc.getOverlay() != null) return;
            // A fresh CI profile opens onboarding before the title screen. Use its normal
            // completion flow so Minecraft can save the setting and run the next-screen callback.
            if (mc.screen instanceof AccessibilityOnboardingScreen onboarding) {
                LoggerFactory.getLogger(TrackerClientSmoke.class).info("Completing first-launch accessibility onboarding");
                onboarding.onClose();
                delay = 40;
                return;
            }
            if (!(mc.screen instanceof TitleScreen)) return;
            mc.options.guiScale().set(2);
            mc.options.renderDistance().set(2);
            mc.options.simulationDistance().set(5);
            mc.options.pauseOnLostFocus = false;
            mc.createWorldOpenFlows().createFreshLevel("tracker-smoke-" + System.currentTimeMillis(),
                    new LevelSettings("Tracker smoke test", GameType.CREATIVE,
                            new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(0, false, false), WorldPresets::createFlatWorldDimensions, mc.screen);
            phase = 1;
            return;
        }
        if (mc.player == null || mc.level == null) return;
        switch (phase) {
            case 1 -> {
                mutateServer(mc, (player, knowledge) -> {
                    knowledge.addResearch(ID);
                    knowledge.addResearch(SCAN);
                    var aer = player.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY)
                            .getOrThrow(ResourceKey.create(IAspect.REGISTRY_KEY, Identifier.parse("thaumaturge:aer")));
                    AspectPoolAccess.spend(player, aer, AspectPoolAccess.amount(player, aer));
                    AspectPoolAccess.refund(player, aer, 4);
                });
                phase++; delay = 40;
            }
            case 2 -> {
                if (mc.screen != null || mc.getOverlay() != null) return;
                mc.getToastManager().clear();
                mc.gui.getChat().clearMessages(true);
                openPositionEditor();
                phase++; delay = 15;
            }
            case 3 -> {
                check(mc.screen instanceof TrackerPositionScreen, "Position hotkey failed before pinning");
                capture(mc, "00-position-example.png");
                click(mc, positionButton(mc, CommonComponents.GUI_DONE));
                check(mc.screen == null && preferences().position() == null, "Closing an untouched editor changed settings");
                phase++; delay = 5;
            }
            case 4 -> {
                mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
                mc.getToastManager().clear();
                mc.gui.getChat().clearMessages(true);
                var holder = mc.player.registryAccess().lookupOrThrow(IResearchEntry.REGISTRY_KEY)
                        .getOrThrow(ResourceKey.create(IResearchEntry.REGISTRY_KEY, ID));
                var screen = new EntryDetailScreen(holder, ID, null);
                mc.setScreen(screen);
                check(((EntryDetailScreenAccessor) (Object) screen).thaumictracker$model().entryId().equals(ID), "Accessor Mixin not applied");
                check(button(mc).getMessage().equals(TrackerSnapshot.tr("track")), "Track button missing");
                var flag = Identifier.parse("thaumaturge:scanned/aspect/thaumaturge/lux");
                var scan = TrackerSnapshot.read(mc.player, SCAN).rows().getFirst();
                check(scan.text().equals(TrackerSnapshot.tr("research", TTTooltips.prereqEntryName(flag))),
                        "Aspect scan label differs from the book");
                var observation = TrackerSnapshot.read(mc.player, ID).rows().getLast();
                check(observation.met() && observation.count().equals("4 / 4"), "Aspect balance did not sync to the client");
                phase++; delay = 20;
            }
            case 5 -> {
                capture(mc, "01-book.png");
                click(mc);
                check(button(mc).getMessage().equals(TrackerSnapshot.tr("untrack")), "Book did not route mouse click to tracker");
                click(mc);
                check(button(mc).getMessage().equals(TrackerSnapshot.tr("track")), "Book did not unpin research");
                click(mc);
                mc.screen.resize(mc.screen.width, mc.screen.height);
                check(mc.screen.children().stream().filter(child -> child instanceof Button b && b.getMessage().equals(TrackerSnapshot.tr("untrack"))).count() == 1,
                        "Resize duplicated or lost tracker button");
                phase++; delay = 20;
            }
            case 6 -> {
                capture(mc, "02-book-tracked.png");
                mc.setScreen(null);
                mutateServer(mc, (player, knowledge) -> {
                    var aer = player.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY)
                            .getOrThrow(ResourceKey.create(IAspect.REGISTRY_KEY, Identifier.parse("thaumaturge:aer")));
                    AspectPoolAccess.spend(player, aer, 2);
                });
                phase++; delay = 30;
            }
            case 7 -> {
                var observation = TrackerSnapshot.read(mc.player, ID).rows().getLast();
                check(!observation.met() && observation.count().equals("2 / 4"), "Spent aspect points did not sync to the client");
                capture(mc, "03-hud.png");
                KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_BRACKET));
                phase++; delay = 15;
            }
            case 8 -> {
                capture(mc, "03-hud-page-2.png");
                KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(org.lwjgl.glfw.GLFW.GLFW_KEY_J));
                phase++; delay = 5;
            }
            case 9 -> {
                check(!preferences().visible(), "Toggle hotkey failed to hide HUD");
                KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(org.lwjgl.glfw.GLFW.GLFW_KEY_J));
                mutateServer(mc, (player, knowledge) -> knowledge.setResearchStage(ID, 1));
                phase++; delay = 30;
            }
            case 10 -> {
                check(preferences().visible(), "Toggle hotkey failed to show HUD");
                var snapshot = TrackerSnapshot.read(mc.player, ID);
                check(snapshot.rows().size() == 1 && snapshot.rows().getFirst().icon().is(Items.GOLDEN_APPLE), "Client mirror did not change stage");
                capture(mc, "04-next-stage.png");
                mutateServer(mc, (player, knowledge) -> knowledge.markComplete(ID));
                phase++; delay = 30;
            }
            case 11 -> {
                check(TrackerSnapshot.read(mc.player, ID).rows().isEmpty(), "Completed client entry still has costs");
                capture(mc, "05-completed.png");
                phase++; delay = 30;
            }
            case 12 -> {
                openPositionEditor();
                phase++; delay = 10;
            }
            case 13 -> {
                check(mc.screen instanceof TrackerPositionScreen, "Position hotkey failed with pinned research");
                var snapshot = TrackerSnapshot.read(mc.player, ID);
                var panel = new TrackerHud().layout(mc.font, snapshot, mc.screen.width, mc.screen.height);
                var initial = panel.bounds(mc.screen.width, mc.screen.height, preferences().position());
                drag((TrackerPositionScreen) mc.screen, initial.x() + 5, initial.y() + 5, -50, -50);
                drag((TrackerPositionScreen) mc.screen, 5, 5, mc.screen.width + 50, mc.screen.height + 50);
                phase++; delay = 10;
            }
            case 14 -> {
                capture(mc, "06-position-bottom-right.png");
                mc.screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_ESCAPE, 0, 0));
                check(mc.screen == null, "Escape did not close the editor");
                check(new TrackerPreferences.Position(1, 1).equals(preferences().position()), "Dragged position did not persist");
                phase++; delay = 10;
            }
            case 15 -> {
                capture(mc, "07-hud-bottom-right.png");
                openPositionEditor();
                phase++; delay = 10;
            }
            case 16 -> {
                check(mc.screen instanceof TrackerPositionScreen, "Failed to reopen the position editor");
                mc.options.guiScale().set(1);
                mc.resizeGui();
                var panel = new TrackerHud().layout(mc.font, TrackerSnapshot.read(mc.player, ID), mc.screen.width, mc.screen.height);
                var corner = panel.bounds(mc.screen.width, mc.screen.height, preferences().position());
                check(corner.x() + corner.width() == mc.screen.width && corner.y() + corner.height() == mc.screen.height,
                        "Panel lost its anchor after changing GUI scale");
                phase++; delay = 10;
            }
            case 17 -> {
                capture(mc, "08-position-after-scale.png");
                click(mc, positionButton(mc, TrackerSnapshot.tr("position.reset")));
                click(mc, positionButton(mc, CommonComponents.GUI_DONE));
                check(mc.screen == null && preferences().position() == null, "Reset did not restore default position");
                mc.options.guiScale().set(2);
                mc.resizeGui();
                phase++; delay = 10;
            }
            case 18 -> {
                LoggerFactory.getLogger(TrackerClientSmoke.class).info("THAUMIC TRACKER CLIENT SMOKE PASSED: mixin, pin/unpin, resize, HUD, hotkey, aspect sync, stage sync, completion, position editor, drag, save, GUI scale and reset");
                mc.stop();
                phase++;
            }
        }
    }
    private static void mutateServer(Minecraft mc, java.util.function.BiConsumer<ServerPlayer, PlayerKnowledge> mutation) {
        var uuid = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(uuid);
            var knowledge = (PlayerKnowledge) KnowledgeAccess.of(player);
            mutation.accept(player, knowledge);
            player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 3));
            player.getInventory().setItem(1, new ItemStack(Items.OAK_PLANKS, 2));
            knowledge.sync(player);
        });
    }
    private static TrackerPreferences preferences() {
        return new TrackerPreferences(net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("thaumictracker.json"));
    }
    private static Button button(Minecraft mc) {
        return mc.screen.children().stream().filter(child -> child instanceof Button b &&
                (b.getMessage().equals(TrackerSnapshot.tr("track")) || b.getMessage().equals(TrackerSnapshot.tr("untrack"))))
                .map(child -> (Button) child).findFirst().orElseThrow();
    }
    private static void click(Minecraft mc) {
        click(mc, button(mc));
    }
    private static void click(Minecraft mc, Button b) {
        var screen = mc.screen;
        var click = new MouseButtonEvent(b.getX() + 5, b.getY() + 5, new MouseButtonInfo(0, 0));
        check(screen.mouseClicked(click, false), "Mouse click not handled");
        if (mc.screen == screen) screen.mouseReleased(click);
    }
    private static void openPositionEditor() {
        KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_K));
    }

    private static Button positionButton(Minecraft mc, Component label) {
        return mc.screen.children().stream()
                .filter(child -> child instanceof Button button && button.getMessage().equals(label))
                .map(child -> (Button) child).findFirst().orElseThrow();
    }

    private static void drag(TrackerPositionScreen screen, double fromX, double fromY, double toX, double toY) {
        var left = new MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_LEFT, 0);
        var start = new MouseButtonEvent(fromX, fromY, left);
        var end = new MouseButtonEvent(toX, toY, left);
        check(screen.mouseClicked(start, false), "Panel did not accept a left click");
        check(screen.mouseDragged(end, toX - fromX, toY - fromY), "Panel did not handle dragging");
        check(screen.mouseReleased(end), "Panel did not finish dragging");
    }

    private static void capture(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), 1, message -> {});
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
