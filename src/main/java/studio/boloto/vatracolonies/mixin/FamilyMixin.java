package studio.boloto.vatracolonies.mixin;

import com.ferreusveritas.dynamictrees.tree.family.Family;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Collection;
import java.util.List;

/**
 * Dynamic Trees adds a tree's branch block to its family's list again for every tree that grows, without looking whether it is there
 * already. After half an hour of new land the lists held millions of entries. They are only used to look a branch up, so once is enough.
 */
@Mixin(value = Family.class, remap = false)
public abstract class FamilyMixin {
    @Redirect(method = "addValidBranches", at = @At(value = "INVOKE", target = "Ljava/util/List;addAll(Ljava/util/Collection;)Z"))
    private boolean vatracolonies$onlyOnce(final List<Object> list, final Collection<?> added) {
        boolean changed = false;
        for (final Object branch : added) {
            if (!list.contains(branch)) changed |= list.add(branch);
        }
        return changed;
    }
}
