package studio.boloto.vatracolonies.menu;

import org.joml.Matrix4f;

/** Where the stick and the blade are. Item pictures are flat squares from 0 to 1 with the grip near the lower left corner. */
final class MenuItems {
    private static final float RAD = (float) (Math.PI / 180);

    private MenuItems() {}

    static Matrix4f at(SceneFile scene, Camper.Thing thing, float size) {
        Matrix4f feet = new Matrix4f().translate(scene.camper[0], 1, scene.camper[1]).rotateY(scene.facing * RAD);
        return upright(feet.translate(thing.at).rotate(thing.turn).scale(size), 0.17f);
    }

    /** Turns the picture so the thing stands upright with its grip at the origin. */
    private static Matrix4f upright(Matrix4f m, float grip) {
        return m.rotateZ(45 * RAD).translate(-grip, -grip, -0.5f);
    }
}
