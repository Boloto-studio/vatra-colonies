package studio.boloto.vatracolonies.menu;

import org.joml.Matrix4f;

/** Where the stick and the blade are. Item pictures are flat squares from 0 to 1 with the grip near the lower left corner. */
final class MenuItems {
    private static final float RAD = (float) (Math.PI / 180);

    private MenuItems() {}

    /**
     * @param angle degrees between the thing and the forearm: 90 points forward from a hanging arm, 180 along the arm
     * @param turn  how far it is tipped to the camper's left, around the forearm
     */
    static Matrix4f held(Matrix4f hand, float angle, float turn, float size) {
        return upright(new Matrix4f(hand).rotateY(turn * RAD).rotateX(angle * RAD).scale(size / CamperBody.PX), 0.17f);
    }

    /** On the ground to the right of the stump, within the camper's reach. */
    static Matrix4f lying(SceneFile scene, boolean blade) {
        Matrix4f m = new Matrix4f().translate(scene.camper[0], 1, scene.camper[1]).rotateY(scene.facing * RAD);
        if (blade) m.translate(-0.52f, 0.93f, -0.35f).rotateX(-0.16f).rotateZ(-0.12f).rotateX((float) Math.PI).rotateY(-0.67f); // leaning on the stump, point down
        else m.translate(-0.5f, 0.045f, -0.2f).rotateY(0.25f).rotateX((float) Math.PI / 2).rotateY((float) Math.PI / 2);
        return upright(m.scale(0.85f), 0.17f);
    }

    /** Turns the picture so the thing stands upright with its grip at the origin. */
    private static Matrix4f upright(Matrix4f m, float grip) {
        return m.rotateZ(45 * RAD).translate(-grip, -grip, -0.5f);
    }
}
