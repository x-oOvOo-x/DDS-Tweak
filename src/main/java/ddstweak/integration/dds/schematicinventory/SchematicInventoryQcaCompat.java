package ddstweak.integration.dds.schematicinventory;

import java.lang.reflect.Method;
import net.minecraft.world.item.ItemStack;

/**
 * Reads CDA's effective shulker capacity and active QCA leases without a hard dependency.
 * 无硬依赖地读取 CDA 的生效潜影盒容量及 QCA 活动租约。
 */
final class SchematicInventoryQcaCompat {
    private static final String LEASE_CLASS =
            "carpetddsaddition.feature.quickcontaineraccess.compat.QuickContainerAccessLease";
    private static boolean resolved;
    private static boolean qcaPresent;
    private static Method capacityMethod;
    private static Method leaseMethod;

    private SchematicInventoryQcaCompat() {}

    static int shulkerCapacity() {
        resolve();
        if (!qcaPresent) return 27;
        if (capacityMethod == null) return 0;
        try {
            Object value = capacityMethod.invoke(null);
            return value instanceof Integer ? (Integer) value : 0;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            return 0;
        }
    }

    // Only call on the integrated server thread, with the original physical stacks.
    // 仅在内置服务端线程传入原始物理物品栈，避免读取租约期间的旧内容。
    static boolean hasLeasedStack(Iterable<ItemStack> stacks) {
        resolve();
        return qcaPresent && hasLeasedStack(stacks, leaseMethod);
    }

    static boolean hasLeasedStack(Iterable<ItemStack> stacks, Method leaseMethod) {
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) continue;
            if (leaseMethod == null) return true;
            try {
                if (!Boolean.FALSE.equals(leaseMethod.invoke(null, stack))) return true;
            } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
                return true;
            }
        }
        return false;
    }

    private static synchronized void resolve() {
        if (resolved) return;
        try {
            Class<?> type = Class.forName(LEASE_CLASS);
            qcaPresent = true;
            capacityMethod = method(type, "shulkerCapacity");
            leaseMethod = method(type, "isHeldByAnyone", ItemStack.class);
        } catch (ClassNotFoundException error) {
            qcaPresent = false;
        } catch (LinkageError | RuntimeException error) {
            qcaPresent = true;
        }
        resolved = true;
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) {
        try {
            return type.getMethod(name, parameters);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            return null;
        }
    }
}
