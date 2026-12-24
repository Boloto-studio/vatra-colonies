package studio.boloto.vatracolonies;

import org.jetbrains.annotations.Nullable;

/** Added to MineColonies' FarmField. The plan is null until a player sets up seasonal planting. */
public interface SeasonalField {
    @Nullable
    SeasonPlan vatra$getPlan();

    void vatra$setPlan(@Nullable SeasonPlan plan);
}
