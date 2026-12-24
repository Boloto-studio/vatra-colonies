package studio.boloto.vatracolonies.warehouse;

import com.minecolonies.api.entity.ai.statemachine.AITarget;
import com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.api.entity.citizen.VisibleCitizenStatus;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingWareHouse;
import com.minecolonies.core.entity.ai.workers.AbstractEntityAIInteract;
import com.minecolonies.core.util.citizenutils.CitizenItemUtils;

/** The manager's routine: look around, walk to a rack, pack or unpack there. */
public class WarehouseManagerAI extends AbstractEntityAIInteract<WarehouseManagerJob, BuildingWareHouse> {
    private static final int LOOK_AGAIN = 100;
    private static final int AFTER_WORK = 40;

    private Packing.Task task;

    @SuppressWarnings("unchecked")
    public WarehouseManagerAI(WarehouseManagerJob job) {
        super(job);
        registerTargets(
                new AITarget<IAIState>(AIWorkerState.IDLE, AIWorkerState.START_WORKING, 1),
                new AITarget<IAIState>(AIWorkerState.START_WORKING, this::lookAround, 20),
                new AITarget<IAIState>(AIWorkerState.CRAFT, this::work, 10));
        worker.setCanPickUpLoot(false);
    }

    private IAIState lookAround() {
        worker.getCitizenData().setVisibleStatus(VisibleCitizenStatus.WORKING);
        task = building.getBuildingLevel() < WarehouseManager.UNLOCK_LEVEL ? null : new Packing(building).next();
        if (task != null) return AIWorkerState.CRAFT;
        if (walkToBuilding()) setDelay(LOOK_AGAIN);
        return AIWorkerState.START_WORKING;
    }

    private IAIState work() {
        if (task == null) return AIWorkerState.START_WORKING;
        if (!walkToWorkPos(task.rack())) return getState();

        // Things may have changed on the way here, so look again before touching anything.
        Packing now = new Packing(building);
        Packing.Task current = now.next();
        if (task.sameAs(current)) {
            int batch = 8 + getPrimarySkillLevel() / 2;
            int done = now.run(new Packing.Task(current.pack(), current.unpack(), Math.min(batch, current.times()), current.rack()));
            if (done > 0) {
                CitizenItemUtils.hitBlockWithToolInHand(worker, task.rack());
                worker.getCitizenExperienceHandler().addExperience(1);
                incrementActionsDoneAndDecSaturation();
                building.markDirty();
                setDelay(AFTER_WORK);
            } else {
                setDelay(LOOK_AGAIN); // The racks are completely full
            }
        }
        task = null;
        return AIWorkerState.START_WORKING;
    }

    /** Nothing is carried around, so there's nothing to drop off or have collected. */
    @Override
    protected int getActionsDoneUntilDumping() {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isAfterDumpPickupAllowed() {
        return false;
    }

    @Override
    public Class<BuildingWareHouse> getExpectedBuildingClass() {
        return BuildingWareHouse.class;
    }
}
