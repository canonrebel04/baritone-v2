package baritone.pathing.calc;

import baritone.api.pathing.calc.IPath;
import baritone.api.pathing.goals.GoalBlock;
import baritone.api.utils.BetterBlockPos;
import baritone.api.utils.PathCalculationResult;
import org.junit.Test;

import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AbstractNodeCostSearchTest {

    @Test
    public void cancelledBeforeWorkerStartsDoesNotCalculate() {
        var start = new BetterBlockPos(0, 64, 0);
        var search = new AbstractNodeCostSearch(start, start.x, start.y, start.z, new GoalBlock(10, 64, 0), null, 16, 0.75f) {
            @Override
            protected Optional<IPath> calculate0(long primaryTimeout, long failureTimeout) {
                throw new AssertionError("A cancelled search must not run");
            }
        };

        search.cancel();

        assertEquals(PathCalculationResult.Type.CANCELLATION, search.calculate(100, 200).getType());
        assertTrue(search.isFinished());
    }
}
