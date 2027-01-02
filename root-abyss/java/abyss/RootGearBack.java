package abyss;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Optional Trinkets Updated 4.2.x bridge. Only the real chest/back slot grants benefits. */
public final class RootGearBack {
    private static final String BACK = "chest/back";
    private static final AtomicBoolean WARNED = new AtomicBoolean();
    private static volatile Access api;
    private static volatile boolean unavailable;
    record Access(Method attachment,Method inventory,Method slotAt,Method get,Method effects,Method hurt,
                  Method slotInventory,Method inventoryAttachment,Method entity,Method cosmetic) {}

    private RootGearBack() {}

    public static boolean installed() {
        return FabricLoader.getInstance().isModLoaded("trinkets_updated") || FabricLoader.getInstance().isModLoaded("trinkets");
    }

    private static void warn(Throwable e) {
        if (WARNED.compareAndSet(false,true))
            System.err.println("[EverTerra Corpsewing] Optional Trinkets bridge: " + e);
    }

    private static synchronized Access access() {
        if (unavailable || !installed()) return null;
        if (api != null) return api;
        try {
            var trinkets = Class.forName("eu.pb4.trinkets.api.TrinketsApi");
            var attachment = Class.forName("eu.pb4.trinkets.api.TrinketAttachment");
            var slot = Class.forName("eu.pb4.trinkets.api.TrinketSlotAccess");
            var inventory = Class.forName("eu.pb4.trinkets.api.TrinketInventory");
            api = new Access(
                trinkets.getMethod("getAttachment",LivingEntity.class),
                attachment.getMethod("getInventory",String.class),
                attachment.getMethod("getSlotAccess",String.class,int.class),
                slot.getMethod("get"),
                slot.getMethod("canApplyEffects"),
                trinkets.getMethod("hurtAndBreakItemStack",ItemStack.class,int.class,LivingEntity.class,slot),
                slot.getMethod("inventory"),
                inventory.getMethod("getAttachment"),
                attachment.getMethod("getEntity"),
                slot.getMethod("cosmetic"));
            return api;
        } catch (ReflectiveOperationException | LinkageError e) {
            unavailable=true;
            warn(e);
            return null;
        }
    }

    private static Object findSlot(Player p, Access a) throws ReflectiveOperationException {
        if (a==null || p==null || RootGear.WINGS==null) return null;
        Object attachment=a.attachment.invoke(null,p);
        if (attachment==null) return null;
        Object inventory=a.inventory.invoke(attachment,BACK);
        if (!(inventory instanceof Container container)) return null;
        for(int i=0;i<container.getContainerSize();i++) {
            Object slot=a.slotAt.invoke(attachment,BACK,i);
            if(slot==null) continue;
            ItemStack stack=(ItemStack)a.get.invoke(slot);
            if(stack!=null && stack.is(RootGear.WINGS) && Boolean.TRUE.equals(a.effects.invoke(slot))) return slot;
        }
        return null;
    }

    /** First effective Corpsewing in chest/back (never a cosmetic stack); chest slot is resolved by caller. */
    public static ItemStack find(Player p) {
        Access a=access();
        try {
            Object slot=findSlot(p,a);
            return slot==null?ItemStack.EMPTY:(ItemStack)a.get.invoke(slot);
        } catch (ReflectiveOperationException | LinkageError e) {
            warn(e);
            return ItemStack.EMPTY;
        }
    }

    /** Use Trinkets' native break/sync callback, never apply a chest equipment break event to a Back stack. */
    public static boolean damage(ServerPlayer p, ItemStack stack, int damage) {
        if (damage<=0 || stack==null || stack.isEmpty()) return false;
        Access a=access();
        try {
            Object slot=findSlot(p,a);
            if (slot==null || a.get.invoke(slot)!=stack) return false;
            a.hurt.invoke(null,stack,damage,p,slot);
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            warn(e);
            return false;
        }
    }

    /** Match only the first active non-cosmetic Back slot for rendering, even if other mods add slots. */
    static boolean isPrimarySlot(Object slot) {
        Access a=access();
        if(a==null || slot==null) return false;
        try {
            if(Boolean.TRUE.equals(a.cosmetic.invoke(slot))) return false;
            Object inv=a.slotInventory.invoke(slot);
            Object attachment=a.inventoryAttachment.invoke(inv);
            Object entity=a.entity.invoke(attachment);
            return entity instanceof Player p && slot.equals(findSlot(p,a));
        } catch (ReflectiveOperationException | LinkageError e) {
            warn(e);
            return false;
        }
    }
}
