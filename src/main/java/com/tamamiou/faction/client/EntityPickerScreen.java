package com.tamamiou.faction.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tamamiou.faction.net.EditorActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public final class EntityPickerScreen extends Screen {
    private final String factionId;
    private final String previousJson;
    private final java.util.Set<String> currentMembers = new java.util.HashSet<>();
    private final List<EntityType<?>> all = new ArrayList<>();
    private final List<Button> entityButtons = new ArrayList<>();
    private final List<Button> entityNavButtons = new ArrayList<>();
    private final Set<String> namespaces = new TreeSet<>();
    private String namespace = "";
    private String filter = "";
    private EntityType<?> selected;
    private EditBox search;
    private int page;
    private int nsPage;
    private float previewYaw = 180.0F;
    private float previewPitch = 0.43633232F;
    private int holdYaw;
    private int holdPitch;
    private LivingEntity previewEntity;
    private EntityType<?> previewEntityType;
    private int x;
    private int y;
    private int w;
    private int h;

    public EntityPickerScreen(String factionId, String previousJson) {
        super(Component.literal("选择生物"));
        this.factionId = factionId;
        this.previousJson = previousJson;
        parseMembers();
        EntityFilter entityFilter = EntityFilter.load();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (id != null && type.canSummon()) {
                Entity entity = Minecraft.getInstance().level == null ? null : type.create(Minecraft.getInstance().level);
                if (entity instanceof net.minecraft.world.entity.Mob mob
                        && !entityFilter.shouldFilter(id, mob.getClass())) {
                    all.add(type);
                    namespaces.add(id.getNamespace());
                }
            }
        }
        all.sort(Comparator.comparing(type -> BuiltInRegistries.ENTITY_TYPE.getKey(type).toString()));
    }

    private void parseMembers() {
        try {
            JsonObject root = JsonParser.parseString(previousJson).getAsJsonObject();
            JsonArray factions = root.getAsJsonArray("factions");
            if (factions == null) return;
            for (JsonElement element : factions) {
                JsonObject faction = element.getAsJsonObject();
                if (!faction.has("id") || !factionId.equals(faction.get("id").getAsString())) continue;
                JsonArray members = faction.getAsJsonArray("members");
                if (members != null) {
                    for (JsonElement member : members) {
                        currentMembers.add(member.getAsString());
                    }
                }
                return;
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void init() {
        x = 8;
        y = 8;
        w = width - 16;
        h = height - 16;
        clearWidgets();
        entityButtons.clear();

        int leftW = Math.max(76, Math.min(110, w / 5));
        int midX = x + leftW + 6;
        int midW = Math.max(130, Math.min(190, w / 3));
        int listTop = y + 38;
        int row = height < 220 ? 18 : 20;
        int max = Math.max(1, (y + h - 54 - listTop) / row);

        int shown = 0;
        List<String> nsList = new ArrayList<>(namespaces);
        int maxNs = Math.max(1, (y + h - 54 - listTop) / row);
        for (int ni = nsPage * maxNs; ni < nsList.size() && shown < maxNs; ni++, shown++) {
            String ns = nsList.get(ni);
            addRenderableWidget(Button.builder(Component.literal(ns), b -> {
                namespace = namespace.equals(ns) ? "" : ns;
                selected = null;
                init();
            }).bounds(x, listTop + shown * row, leftW, 16).build());
        }
        if (nsPage > 0) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                nsPage--;
                init();
            }).bounds(x, y + h - 46, 30, 16).build());
        }
        if ((nsPage + 1) * maxNs < nsList.size()) {
            addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                nsPage++;
                init();
            }).bounds(x + 34, y + h - 46, 30, 16).build());
        }

        search = new EditBox(font, midX, y + 6, midW, 16, Component.literal("搜索 ID/名称"));
        search.setValue(filter);
        search.setResponder(value -> {
            filter = value;
            page = 0;
            fillEntityButtons(midX, listTop, midW, row, max);
        });
        addRenderableWidget(search);

        int previewX = midX + midW + 8;
        int previewW = x + w - previewX;
        int actionW = Math.max(80, (previewW - 2) / 2);
        addRenderableWidget(Button.builder(Component.literal("添加选中"), b -> {
            if (selected != null) {
                ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(selected);
                if (id != null) {
                    PacketDistributor.sendToServer(new EditorActionPayload("add_member", factionId, id.toString(), ""));
                    onClose();
                }
            }
        }).bounds(previewX, y + h - 24, actionW, 18).build());
        addRenderableWidget(Button.builder(Component.literal("移除选中"), b -> {
            if (selected != null) {
                ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(selected);
                if (id != null) {
                    PacketDistributor.sendToServer(new EditorActionPayload("remove_member", factionId, id.toString(), ""));
                    onClose();
                }
            }
        }).bounds(previewX + actionW + 2, y + h - 24, actionW, 18).build());

        int cx = previewX + Math.max(24, previewW / 2);
        int cy = y + h - 84;
        addRenderableWidget(Button.builder(Component.literal("↑"), b -> {
            holdPitch = 1;
            previewPitch = Math.min(1.3F, previewPitch + 0.12F);
        }).bounds(cx - 9, cy - 20, 18, 16).build());
        addRenderableWidget(Button.builder(Component.literal("↓"), b -> {
            holdPitch = -1;
            previewPitch = Math.max(-0.3F, previewPitch - 0.12F);
        }).bounds(cx - 9, cy + 16, 18, 16).build());
        addRenderableWidget(Button.builder(Component.literal("←"), b -> {
            holdYaw = 1;
            previewYaw += 15.0F;
        }).bounds(cx - 29, cy - 2, 18, 16).build());
        addRenderableWidget(Button.builder(Component.literal("→"), b -> {
            holdYaw = -1;
            previewYaw -= 15.0F;
        }).bounds(cx + 11, cy - 2, 18, 16).build());

        fillEntityButtons(midX, listTop, midW, row, max);
        addRenderableWidget(Button.builder(Component.literal("返回"), b ->
                        net.minecraft.client.Minecraft.getInstance().setScreen(new FactionEditorScreen(previousJson, factionId)))
                .bounds(midX, y + h - 24, midW, 18).build());
    }

    private void fillEntityButtons(int midX, int listTop, int midW, int row, int max) {
        for (Button button : entityButtons) {
            removeWidget(button);
        }
        entityButtons.clear();
        for (Button button : entityNavButtons) {
            removeWidget(button);
        }
        entityNavButtons.clear();
        List<EntityType<?>> filtered = all.stream()
                .filter(type -> namespace.isEmpty()
                        || BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(namespace))
                .filter(type -> {
                    if (filter.isBlank()) return true;
                    String key = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString().toLowerCase();
                    String name = type.getDescription().getString().toLowerCase();
                    return key.contains(filter.toLowerCase()) || name.contains(filter.toLowerCase());
                })
                .toList();
        for (int i = page * max; i < filtered.size() && i < (page + 1) * max; i++) {
            EntityType<?> type = filtered.get(i);
            ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            String label = type.getDescription().getString();
            boolean member = entityId != null && currentMembers.contains(entityId.toString());
            String prefix = member ? "[已] " : "";
            String text = label.length() > 18 ? label.substring(0, 17) + "…" : label;
            Button button = Button.builder(Component.literal(prefix + text), b -> {
                selected = type;
            }).bounds(midX, listTop + (i - page * max) * row, midW, 16).build();
            entityButtons.add(button);
            addRenderableWidget(button);
        }
        if (page > 0) {
            Button prev = Button.builder(Component.literal("<"), b -> {
                page--;
                init();
            }).bounds(midX, y + h - 46, Math.max(28, (midW - 2) / 2), 16).build();
            entityNavButtons.add(prev);
            addRenderableWidget(prev);
        }
        if ((page + 1) * max < filtered.size()) {
            int prevW = Math.max(28, (midW - 2) / 2);
            Button next = Button.builder(Component.literal(">"), b -> {
                page++;
                init();
            }).bounds(midX + prevW + 2, y + h - 46, prevW, 16).build();
            entityNavButtons.add(next);
            addRenderableWidget(next);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xFF0B0B12);
        graphics.fill(x, y, x + w, y + h, 0xFF12121C);
        graphics.drawString(font, "选择生物", x + 6, y + 6, 0xFFFFFF, false);
        graphics.drawString(font, "按模组", x + 4, y + 24, 0xAAAAAA, false);
        graphics.drawString(font, "列表", x + w / 5 + 10, y + 24, 0xAAAAAA, false);
        int midX = x + w / 5 + 6;
        int midW = Math.max(130, Math.min(190, w / 3));
        int previewX = midX + midW + 8;
        graphics.drawString(font, trimToWidth(factionId, x + w - previewX - 8), previewX, y + 6, 0x999999, false);
        if (selected != null) {
            ResourceLocation selectedId = BuiltInRegistries.ENTITY_TYPE.getKey(selected);
            graphics.drawString(font, trimToWidth(selectedId == null ? "" : selectedId.toString(),
                    x + w - previewX - 8), previewX, y + 18, 0xCCCCCC, false);
            boolean member = selectedId != null && currentMembers.contains(selectedId.toString());
            graphics.drawString(font, member ? "已在阵营" : "未加入",
                    previewX, y + 30, member ? 0x66DD66 : 0x777777, false);
            String issue = previewIssue(selectedId);
            if (!issue.isBlank()) {
                graphics.drawString(font, issue, previewX, y + 42, 0xE0B050, false);
            }
            renderEntity(graphics, previewX + (x + w - previewX) / 2, y + Math.max(70, h / 2), 40);
        } else {
            graphics.drawString(font, "点击左侧生物预览", previewX, y + h / 2, 0x777777, false);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private static String previewIssue(ResourceLocation id) {
        if (id == null) {
            return "";
        }
        return switch (id.toString()) {
            case "irons_spellbooks:firefly_swarm" -> "法术弹体：没有可见模型";
            case "twilightforest:plateau_boss" -> "技术实体：没有可见模型";
            case "nomansland:living_pot" -> "模型需要罐体数据";
            default -> "";
        };
    }

    private static String trimToWidth(String value, int width) {
        if (value == null) {
            return "";
        }
        int max = Math.max(8, width / 6);
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }

    @Override
    public void tick() {
        if (previewEntity != null) {
            previewEntity.tickCount++;
        }
        if (holdYaw != 0) {
            previewYaw += holdYaw * 3.0F;
        }
        if (holdPitch != 0) {
            previewPitch = Math.max(-0.3F, Math.min(1.3F, previewPitch + holdPitch * 0.025F));
        }
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        holdYaw = 0;
        holdPitch = 0;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private static void prepareSpecialPreview(LivingEntity living) {
        String className = living.getClass().getName();
        // Iron's Spellbooks renders the ice spider relative to its wall normal.
        // A fresh preview entity has a zero normal, which produces NaN rotation and hides the model.
        if (className.equals("io.redspace.ironsspellbooks.entity.mobs.ice_spider.IceSpiderEntity")) {
            setVec3Field(living, "normal", new net.minecraft.world.phys.Vec3(0, 1, 0));
            setVec3Field(living, "lastNormal", new net.minecraft.world.phys.Vec3(0, 1, 0));
        }
        // Twilight Forest snow guardians are armor-only models; give the preview a visible set.
        if (className.equals("twilightforest.entity.monster.SnowGuardian")) {
            living.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
            living.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
            living.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_LEGGINGS));
            living.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_BOOTS));
        }
        // Rising zombies stay invisible until their rising counter is high enough.
        if (className.equals("twilightforest.entity.monster.RisingZombie")) {
            setRisingTicks(living);
        }
    }

    private static void setVec3Field(LivingEntity living, String name, net.minecraft.world.phys.Vec3 value) {
        try {
            java.lang.reflect.Field field = living.getClass().getField(name);
            field.set(living, value);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    @SuppressWarnings("unchecked")
    private static void setRisingTicks(LivingEntity living) {
        try {
            java.lang.reflect.Field field = living.getClass().getDeclaredField("RISING_TICKS");
            field.setAccessible(true);
            net.minecraft.network.syncher.EntityDataAccessor<Integer> accessor =
                    (net.minecraft.network.syncher.EntityDataAccessor<Integer>) field.get(null);
            living.getEntityData().set(accessor, 20);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private void renderEntity(GuiGraphics graphics, int px, int py, int scale) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || selected == null) {
            return;
        }
        if (previewEntity == null || previewEntityType != selected || previewEntity.level() != mc.level) {
            Entity entity = selected.create(mc.level);
            if (!(entity instanceof LivingEntity living)) {
                previewEntity = null;
                previewEntityType = null;
                return;
            }
            previewEntity = living;
            previewEntityType = selected;
            living.setPos(0, 0, 0);
            living.setNoGravity(true);
            living.setInvulnerable(true);
            living.setDeltaMovement(0, 0, 0);
            living.walkAnimation.setSpeed(0.0F);
            living.attackAnim = 0.0F;
            living.hurtTime = 0;
            prepareSpecialPreview(living);
        }

        LivingEntity living = previewEntity;
        living.setPos(0, 0, 0);
        living.setYRot(previewYaw);
        living.setYHeadRot(previewYaw);
        living.setYBodyRot(previewYaw);
        living.setXRot(0);
        float size = Math.max(living.getDimensions(net.minecraft.world.entity.Pose.STANDING).width(),
                living.getDimensions(net.minecraft.world.entity.Pose.STANDING).height()) / 1.95F;
        float entityScale = scale / Math.max(1.0F, size);
        org.joml.Quaternionf rotation = new org.joml.Quaternionf()
                .rotationXYZ(previewPitch, 0.0F, (float) Math.PI);
        InventoryScreen.renderEntityInInventory(graphics, (float) px, (float) py, entityScale,
                new org.joml.Vector3f(), rotation, new org.joml.Quaternionf(), living);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
