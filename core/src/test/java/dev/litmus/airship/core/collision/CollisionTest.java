package dev.litmus.airship.core.collision;

import static dev.litmus.airship.core.collision.ResolutionResult.ResolutionStatus.*;

import static org.junit.jupiter.api.Assertions.*;

import dev.litmus.airship.core.math.*;

import org.junit.jupiter.api.Test;

import java.util.List;

class CollisionTest {
    private final Aabb3d cube = new Aabb3d(-1, -1, -1, 1, 1, 1);
    private final OrientedBox2D entity =
            OrientedBox2D.fromLocalAabb(cube, new ShipPose(0, 0, 0, 0));

    @Test
    void axes() {
        assertEquals(new WorldVec(0, 2, 0), Sat5Axis.test(entity, cube).mtv());
        double h = Math.sqrt(.5);
        for (double yaw : new double[] {0, Math.PI / 4}) {
            var box = OrientedBox2D.fromLocalAabb(cube, new ShipPose(0, 0, 0, yaw));
            for (var n :
                    List.of(
                            new WorldVec(0, 1, 0),
                            new WorldVec(1, 0, 0),
                            new WorldVec(0, 0, -1),
                            box.localX(),
                            box.localZ())) {
                double distance = (yaw == 0 || n.y() != 0 ? 2 : 1 + 2 * h) - .1;
                var obstacle =
                        cube.translate(-distance * n.x(), -distance * n.y(), -distance * n.z());
                var hit = Sat5Axis.test(box, obstacle);
                assertTrue(hit.colliding());
                assertEquals(.1, hit.penetration(), 1e-12);
                assertEquals(.1 * n.x(), hit.mtv().x(), 1e-12);
                assertEquals(.1 * n.y(), hit.mtv().y(), 1e-12);
                assertEquals(.1 * n.z(), hit.mtv().z(), 1e-12);
                assertFalse(Sat5Axis.test(box.translate(hit.mtv()), obstacle).colliding());
            }
        }
        assertFalse(Sat5Axis.test(entity, new Aabb3d(0, 0, 0, 0, 0, 0)).colliding());
        assertFalse(Sat5Axis.test(entity, cube.translate(2, 0, 0)).colliding());
    }

    @Test
    void walls() {
        var left = new Aabb3d(-4, -4, -4, -.8, 4, 4);
        var right = new Aabb3d(.8, -4, -4, 4, 4, 4);
        var back = new Aabb3d(-4, -4, -4, 4, 4, -.8);
        assertEquals(CLEAR, MultiBoxResolver.resolve(entity, List.of()).status());
        var corner = MultiBoxResolver.resolve(entity, List.of(left, back));
        assertEquals(CONVERGED, corner.status());
        assertTrue(corner.iterationsUsed() <= 4);
        assertEquals(.2, corner.totalCorrection().x(), 1e-12);
        assertEquals(.2, corner.totalCorrection().z(), 1e-12);
        var pinch = MultiBoxResolver.resolve(entity, List.of(left, right));
        assertEquals(PINCHED, pinch.status());
        assertEquals(.4, pinch.maxResidualPenetration(), 1e-12);
        assertEquals(CONVERGED, MultiBoxResolver.resolve(entity, List.of(left), 1).status());
        assertThrows(
                IllegalArgumentException.class,
                () -> MultiBoxResolver.resolve(entity, List.of(), 9));
    }
}
