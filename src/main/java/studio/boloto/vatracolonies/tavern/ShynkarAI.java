package studio.boloto.vatracolonies.tavern;

import com.minecolonies.api.colony.interactionhandling.ChatPriority;
import com.minecolonies.api.entity.ai.statemachine.AITarget;
import com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.api.entity.citizen.VisibleCitizenStatus;
import com.minecolonies.api.util.InventoryUtils;
import com.minecolonies.core.colony.buildings.DefaultBuildingInstance;
import com.minecolonies.core.colony.interactionhandling.StandardInteraction;
import com.minecolonies.core.entity.ai.workers.AbstractEntityAIInteract;
import com.minecolonies.core.util.citizenutils.CitizenItemUtils;
import lekavar.lma.drinkbeer.blockentities.BeerBarrelBlockEntity;
import lekavar.lma.drinkbeer.recipes.BrewingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** The shynkar's day: collect finished beer, fill free kegs, ask for what's missing. */
public class ShynkarAI extends AbstractEntityAIInteract<ShynkarJob, DefaultBuildingInstance> {
    private static final int LOOK_AGAIN = 100;
    /** Asks for this many brews' worth at once, so couriers don't run for three wheat. */
    private static final int BREWS_PER_REQUEST = 4;

    private BlockPos target;
    private BrewingRecipe recipe;

    @SuppressWarnings("unchecked")
    public ShynkarAI(ShynkarJob job) {
        super(job);
        registerTargets(
                new AITarget<IAIState>(AIWorkerState.IDLE, AIWorkerState.START_WORKING, 1),
                new AITarget<IAIState>(AIWorkerState.START_WORKING, this::lookAround, 20),
                new AITarget<IAIState>(AIWorkerState.CRAFT, this::work, 10));
        worker.setCanPickUpLoot(false);
    }

    private IAIState lookAround() {
        worker.getCitizenData().setVisibleStatus(VisibleCitizenStatus.WORKING);
        target = null;
        recipe = null;
        List<BeerBarrelBlockEntity> kegs = Shynkar.kegs(building);
        if (kegs.isEmpty()) {
            worker.getCitizenData().triggerInteraction(new StandardInteraction(Component.translatable(Shynkar.NO_KEG), ChatPriority.BLOCKING));
        }
        BeerBarrelBlockEntity free = null;
        for (BeerBarrelBlockEntity keg : kegs) {
            if (Kegs.isDone(keg)) {
                target = keg.getBlockPos();
                return AIWorkerState.CRAFT;
            }
            if (free == null && Kegs.isFree(keg)) free = keg;
        }
        if (free != null) {
            recipe = nextBeer(kegs);
            if (recipe != null) {
                target = free.getBlockPos();
                return AIWorkerState.CRAFT;
            }
        }
        if (walkToBuilding()) setDelay(LOOK_AGAIN);
        return AIWorkerState.START_WORKING;
    }

    /** The beer there's least of, if everything for it is here. Whatever is missing gets requested. */
    private BrewingRecipe nextBeer(List<BeerBarrelBlockEntity> kegs) {
        record Choice(BrewingRecipe recipe, int have) {}
        List<Choice> wanted = new ArrayList<>();
        for (BrewingRecipe beer : Kegs.recipes(world)) {
            ItemStack result = Kegs.beer(beer);
            if (Shynkar.isOff(building, result)) continue;
            Predicate<ItemStack> same = stack -> stack.is(result.getItem());
            int have = InventoryUtils.getCountFromBuilding(building, same) + InventoryUtils.getItemCountInItemHandler(getInventory(), same)
                    + kegs.stream().map(Kegs::content).filter(same).mapToInt(ItemStack::getCount).sum();
            if (have < Shynkar.beerToKeep(building)) wanted.add(new Choice(beer, have));
        }
        wanted.sort(Comparator.comparingInt(Choice::have));
        BrewingRecipe ready = null;
        for (Choice choice : wanted) if (fetch(choice.recipe()) && ready == null) ready = choice.recipe();
        return ready;
    }

    /** Takes the ingredients and mugs from the tavern's storage. */
    private boolean fetch(BrewingRecipe beer) {
        boolean all = true;
        List<Ingredient> ingredients = beer.getIngredients();
        for (int i = 0; i < ingredients.size(); i++) {
            Ingredient ingredient = ingredients.get(i);
            if (Kegs.isWater(ingredient) || ingredient.getItems().length == 0) continue;
            ItemStack example = ingredient.getItems()[0];
            boolean counted = false;
            for (int before = 0; before < i; before++) counted |= !Kegs.isWater(ingredients.get(before)) && ingredients.get(before).test(example);
            if (counted) continue;
            int count = (int) ingredients.stream().filter(other -> !Kegs.isWater(other) && other.test(example)).count();
            all &= fetch(ingredient, example, count);
        }
        ItemStack mug = beer.getBeerCup();
        return fetch(stack -> stack.is(mug.getItem()), mug, mug.getCount()) && all;
    }

    private boolean fetch(Predicate<ItemStack> matches, ItemStack example, int count) {
        int missing = count - InventoryUtils.getItemCountInItemHandler(getInventory(), matches);
        if (missing <= 0) return true;
        if (InventoryUtils.getCountFromBuilding(building, matches) >= missing) {
            for (int tries = 0; tries < 5 && missing > 0; tries++) {
                InventoryUtils.transferXOfFirstSlotInProviderWithIntoNextFreeSlotInItemHandler(building, matches, missing, getInventory());
                missing = count - InventoryUtils.getItemCountInItemHandler(getInventory(), matches);
            }
            return missing <= 0;
        }
        ItemStack ask = example.copyWithCount(1);
        checkIfRequestForItemExistOrCreateAsync(ask, Math.min(ask.getMaxStackSize(), count * BREWS_PER_REQUEST), count);
        return false;
    }

    private IAIState work() {
        if (target == null || !(world.getBlockEntity(target) instanceof BeerBarrelBlockEntity keg)) return AIWorkerState.START_WORKING;
        if (!walkToWorkPos(target)) return getState();

        // A player may have used the keg in the meantime, so look again before touching it.
        boolean worked = false;
        if (Kegs.isDone(keg)) {
            for (ItemStack stack : Kegs.empty(keg)) {
                ItemStack left = InventoryUtils.addItemStackToItemHandlerWithResult(getInventory(), stack);
                if (!left.isEmpty()) Block.popResource(world, target, left);
            }
            incrementActionsDoneAndDecSaturation(); // Makes him put the beer away
            worked = true;
        } else if (recipe != null && Kegs.isFree(keg) && fetch(recipe)) {
            worked = fill(keg);
        }
        if (worked) {
            CitizenItemUtils.hitBlockWithToolInHand(worker, target);
            worker.getCitizenExperienceHandler().addExperience(2);
            building.markDirty();
        }
        target = null;
        recipe = null;
        return AIWorkerState.START_WORKING;
    }

    private boolean fill(BeerBarrelBlockEntity keg) {
        List<ItemStack> ingredients = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) ingredients.add(Kegs.isWater(ingredient) ? new ItemStack(Items.WATER_BUCKET) : take(ingredient, 1));
        ItemStack mug = recipe.getBeerCup();
        ItemStack mugs = take(stack -> stack.is(mug.getItem()), mug.getCount());
        // Level 1 brews at normal speed, level 50 in half the time
        double timeFactor = 1 - Math.min(50, getPrimarySkillLevel()) / 100.0;
        if (Kegs.start(keg, recipe, ingredients, mugs, timeFactor)) return true;
        for (ItemStack stack : ingredients) if (!stack.is(Items.WATER_BUCKET)) InventoryUtils.addItemStackToItemHandler(getInventory(), stack);
        InventoryUtils.addItemStackToItemHandler(getInventory(), mugs);
        return false;
    }

    private ItemStack take(Predicate<ItemStack> matches, int count) {
        ItemStack taken = ItemStack.EMPTY;
        for (int slot = 0; slot < getInventory().getSlots() && taken.getCount() < count; slot++) {
            ItemStack there = getInventory().getStackInSlot(slot);
            if (there.isEmpty() || !matches.test(there) || !taken.isEmpty() && !ItemStack.isSameItemSameTags(taken, there)) continue;
            ItemStack part = getInventory().extractItem(slot, count - taken.getCount(), false);
            if (taken.isEmpty()) taken = part;
            else taken.grow(part.getCount());
        }
        return taken;
    }

    @Override
    protected int getActionsDoneUntilDumping() {
        return 1;
    }

    /** The beer stays in the tavern. */
    @Override
    public boolean isAfterDumpPickupAllowed() {
        return false;
    }

    @Override
    public Class<DefaultBuildingInstance> getExpectedBuildingClass() {
        return DefaultBuildingInstance.class;
    }
}
