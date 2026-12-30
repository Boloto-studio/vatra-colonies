package studio.boloto.vatracolonies.citybook;

import net.minecraft.world.entity.Pose;
import com.mojang.blaze3d.systems.RenderSystem;
import com.ldtteam.blockui.BOGuiGraphics;
import com.ldtteam.blockui.Pane;
import com.ldtteam.blockui.PaneParams;
import com.ldtteam.blockui.controls.Button;
import com.ldtteam.blockui.controls.TextFieldVanilla;
import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.entity.citizen.Skill;
import com.minecolonies.api.inventory.InventoryCitizen;
import com.minecolonies.core.client.gui.containers.WindowCitizenInventory;
import com.minecolonies.core.colony.buildings.moduleviews.WorkerBuildingModuleView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import studio.boloto.vatracolonies.menus.Art;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Small things the city book's pages are made of, for what MineColonies' layouts have no control for. */
public final class CityParts {
    private CityParts() {}

    static void meter(GuiGraphics g, int x, int y, int w, double full, int color) {
        g.fill(x, y, x + w, y + 7, 0xFF7A4F33);
        g.fill(x + 1, y + 1, x + w - 1, y + 6, 0xFFE8CDB4);
        int to = x + 1 + (int) Math.round((w - 2) * Math.max(0, Math.min(1, full)));
        if (to > x + 1) {
            g.fill(x + 1, y + 1, to, y + 6, color);
            g.fill(x + 1, y + 1, to, y + 2, 0x33FFFFFF);
        }
    }

    /** An input that says what it's for while it's empty. */
    public static final class Search extends TextFieldVanilla {
        private final String hint;

        public Search(PaneParams params) {
            super(params);
            hint = I18n.get(params.getString("hint", "").replaceAll("^\\$\\((.*)\\)$", "$1"));
        }

        @Override
        public void drawSelf(BOGuiGraphics g, double mx, double my) {
            super.drawSelf(g, mx, my);
            if (getText().isEmpty()) Art.text(g, hint, x + 6, y + (height - 8) / 2f, 0xFFA97A58, 0);
        }
    }

    /** A citizen's head and shoulders in a frame. */
    public static final class Face extends Pane {
        /** The skins of citizens seen since the game started, for when they are too far away to be drawn. */
        private static final Map<String, ResourceLocation> SEEN = new HashMap<>();

        public ICitizenDataView citizen;

        public Face(PaneParams params) {
            super(params);
        }

        @Override
        public void drawSelf(BOGuiGraphics g, double mx, double my) {
            g.fill(x - 3, y - 3, x + width + 3, y + height + 3, 0xFF280902);
            g.fill(x - 2, y - 2, x + width + 2, y + height + 2, 0xFF845937);
            g.fill(x, y, x + width, y + height, 0xFFC79A78);
            Entity entity = citizen == null || Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(citizen.getEntityId());
            String who = citizen == null ? "" : citizen.getColonyId() + ":" + citizen.getId();
            if (entity instanceof AbstractEntityCitizen near && citizen.getCustomTexture() == null) SEEN.put(who, near.getTexture());
            if (entity instanceof LivingEntity living) {
                g.flush();
                int scale = width;
                scissorsStart(g.pose(), width, height);
                // BlockUI changes the view without switching it on. Hats and armour do switch it on, and would land in front of the face.
                RenderSystem.applyModelViewMatrix();
                Pose pose = living.getPose();
                if (pose == Pose.SLEEPING) living.setPose(Pose.STANDING); // or the picture shows them lying down, from above
                try {
                    float tall = living.isBaby() ? .95f : 1.8f;
                    CityStorage.unnamed(() -> WindowCitizenInventory.renderEntityInInventoryFollowsAngle(g, x + width / 2, y + 9 + Math.round(tall * scale), scale, .35f, 0, living));
                } finally {
                    if (pose == Pose.SLEEPING) living.setPose(pose);
                }
                scissorsEnd(g);
            } else {
                // too far away: the face alone, or only a shape if they weren't seen yet
                int head = width * 5 / 8, left = x + (width - head) / 2, top = y + height / 6, shade = 0xFF936946;
                ResourceLocation skin = SEEN.get(who);
                g.fill(x + width / 8, y + height - height / 5, x + width - width / 8, y + height, shade);
                if (skin == null) {
                    g.fill(left, top, left + head, top + head, shade);
                } else {
                    Art.see();
                    g.blit(skin, left, top, head, head, 8, 8, 8, 8, 128, 64);
                    g.blit(skin, left - 1, top - 1, head + 2, head + 2, 40, 8, 8, 8, 128, 64);
                }
            }
            g.flush();
        }
    }

    /** How high a skill is, or the mood. */
    public static final class Meter extends Pane {
        private final String of;

        public Meter(PaneParams params) {
            super(params);
            of = params.getString("of", "");
        }

        @Override
        public void drawSelf(BOGuiGraphics g, double mx, double my) {
            CityBook book = CityLayouts.book(window);
            ICitizenDataView citizen = book == null ? null : book.citizen();
            if (citizen == null) return;
            if (of.equals("mood")) {
                double mood = citizen.getHappiness();
                meter(g, x, y, width, mood / 10, mood >= 7 ? 0xFF4C6C52 : mood >= 4 ? 0xFFAD8854 : 0xFF93171D);
                return;
            }
            Skill skill = null;
            for (Skill each : Skill.values()) if (each.name().toLowerCase(Locale.ROOT).equals(of)) skill = each;
            // only creative players may change skills
            Pane change = window.findPaneByID(of + "_bts");
            if (change != null) change.setVisible(change.isEnabled());
            if (skill != null) meter(g, x, y, width, citizen.getCitizenSkillHandler().getLevel(skill) / 50.0, matters(citizen, skill) ? 0xFF93171D : 0xFFAD8854);
        }

        private static boolean matters(ICitizenDataView citizen, Skill skill) {
            IColonyView colony = IColonyManager.getInstance().getColonyView(citizen.getColonyId(), Minecraft.getInstance().level.dimension());
            IBuildingView work = colony == null || citizen.getWorkBuilding() == null || citizen.getJobView() == null ? null : colony.getBuilding(citizen.getWorkBuilding());
            if (work == null) return false;
            for (WorkerBuildingModuleView job : work.getModuleViews(WorkerBuildingModuleView.class)) {
                if (job.getJobEntry() == citizen.getJobView().getEntry()) return job.getPrimarySkill() == skill || job.getSecondarySkill() == skill;
            }
            return false;
        }
    }

    /** What a citizen wears and carries, to look at only. */
    public static final class Carry extends Pane {
        public Carry(PaneParams params) {
            super(params);
        }

        @Override
        public void drawSelf(BOGuiGraphics g, double mx, double my) {
            CityBook book = CityLayouts.book(window);
            ICitizenDataView citizen = book == null ? null : book.citizen();
            if (citizen == null) return;
            Art.text(g, I18n.get("gui.vatracolonies.citybook.wearing"), x, y, 0xFF93171D, 0);
            EquipmentSlot[] worn = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            InventoryCitizen bag = citizen.getInventory();
            for (int k = 0; k < 4; k++) item(g, bag == null ? ItemStack.EMPTY : bag.getArmorInSlot(worn[k]), x + 22 * k, y + 12);
            Art.text(g, I18n.get("gui.vatracolonies.citybook.trunk"), x, y + 42, 0xFF93171D, 0);
            int shown = 0;
            for (int k = 0; bag != null && k < bag.getSlots() && shown < 40; k++) {
                ItemStack stack = bag.getStackInSlot(k);
                if (stack.isEmpty()) continue;
                item(g, stack, x + 21 * (shown % 10), y + 54 + 21 * (shown / 10));
                shown++;
            }
            if (shown == 0) Art.text(g, I18n.get("gui.vatracolonies.citybook.nothing"), x, y + 56, 0xFF7A4F33, 0);
            g.flush();
        }

        private static void item(BOGuiGraphics g, ItemStack stack, int x, int y) {
            CityRow.slot(g, x, y);
            if (stack.isEmpty()) return;
            g.renderFakeItem(stack, x + 1, y + 1);
            g.renderItemDecorations(Minecraft.getInstance().font, stack, x + 1, y + 1);
        }
    }

    /** The ploughed land around the scarecrow and how big it is, read from the four buttons around it. */
    public static final class Field extends Pane {
        public Field(PaneParams params) {
            super(params);
        }

        private int reach(String side) {
            Button button = window.findPaneOfTypeByID("dir-resize-" + side, Button.class);
            try {
                return button == null ? 0 : Integer.parseInt(button.getTextAsString());
            } catch (NumberFormatException none) {
                return 0;
            }
        }

        @Override
        public void drawSelf(BOGuiGraphics g, double mx, double my) {
            int north = reach("north"), south = reach("south"), west = reach("west"), east = reach("east");
            if (north + south + west + east == 0) return;
            g.fill(x - 4, y - 4, x + width + 4, y + height + 4, 0xFF280902);
            g.fill(x - 3, y - 3, x + width + 3, y + height + 3, 0xFF845937);
            Art.see();
            for (int k = 0; k < width; k += 16) for (int j = 0; j < height; j += 16) {
                g.blit(new ResourceLocation("textures/block/coarse_dirt.png"), x + k, y + j, 0, 0, Math.min(16, width - k), Math.min(16, height - j), 16, 16);
            }
            // each block of the field, with the scarecrow in the middle
            int cell = Math.max(3, Math.min(width / (2 * Math.max(west, east) + 1), height / (2 * Math.max(north, south) + 1)));
            int cx = x + width / 2 - cell / 2, cy = y + height / 2 - cell / 2;
            for (int k = -west; k <= east; k++) for (int j = -north; j <= south; j++) {
                g.fill(cx + k * cell, cy + j * cell, cx + (k + 1) * cell - 1, cy + (j + 1) * cell - 1, (k + j & 1) == 0 ? 0xFF7F9A3A : 0xFF6B8733);
            }
            g.fill(x + width / 2 - 10, y + height / 2 - 10, x + width / 2 + 10, y + height / 2 + 10, 0xFF280902);
            g.fill(x + width / 2 - 9, y + height / 2 - 9, x + width / 2 + 9, y + height / 2 + 9, 0xFFFFF0D8);
            Art.centered(g, I18n.get("gui.vatracolonies.citybook.size", west + east + 1, north + south + 1), x + width / 2f, y + height + 34, Art.INK, 0);
            g.flush();
        }
    }
}
