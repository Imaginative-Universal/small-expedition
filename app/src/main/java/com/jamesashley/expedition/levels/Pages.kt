package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*

/**
 * The eight expeditions, one page of design/levels/ each, numbers in centimetres as there. The numbers here and in the
 * pages' tables are the same; [Check] judges them (LevelsTest). `red`: must be too steep; `pays` and `dear`: other ways the
 * coil does and does not pay for.
 */
internal object Pages {
    val first = draw(1, "First Rope", Sky.Dawn) {
        seed = 23
        ledge("camp", -28, 6, 19); ledge("knee", 8, 14, 20); ledge("east", 33, 32, 11); ledge("shelf", -24, 29, 10); ledge("nose", -10, 42, 22); ledge("top", 0, 54, 5)
        peak(0, 58, -8, 0, -6, 36); peak(30, 34, -4, 32, -4, 18)
        leg(0.60f, "knee"); leg(1.00f, "east top")
        red("knee-top shelf-top"); shut("knee-nose"); pays(2, "shelf nose top")
        find = Find("mitten", "top"); diary = "Hob left before breakfast. He dropped a mitten. We follow."
    }
    val down = draw(2, "The Long Way Down", Sky.Noon, Idea.Zip) {
        seed = 237
        ledge("camp", -34, 36, 15); ledge("meadow", 28, 13, 22); ledge("rib", 2, 31, 8); ledge("crown", 31, 46, 9); ledge("top", -3, 59, 4)
        peak(-3, 71, -10, -3, -8, 26); peak(33, 58, -10, 31, -8, 22); peak(-33, 46, -8, -33, -6, 22)
        leg(0.88f, "meadow"); leg(0.48f, "rib"); leg(0.45f, "crown"); leg(0.52f, "top")
        zip("camp-meadow"); shut("meadow-crown rib-top")
        find = Find("campfire", "top"); diary = "His campfire is cold. He never even finished his tea."
    }
    val hand = draw(3, "A Helping Hand", Sky.Dusk, Idea.Palm, Idea.Zip) {
        seed = 303
        ledge("camp", -32, 12, 20); ledge("turret", 14, 16, 21); ledge("knob", 37, 28, 13); ledge("crown", 22, 51, 11); ledge("bell", -25, 55, 12)
        peak(-29, 70, -6, -29, -4, 24); peak(24, 64, -8, 25, -6, 20)
        leg(0.05f, "turret"); leg(0.40f, "knob crown"); leg(0.25f, "bell")
        palm("camp-turret knob-crown crown-bell"); shut("knob-crown turret-crown")
        find = Find("mitten", "bell"); diary = "His other mitten. His hands will be freezing. Best hurry."
    }
    val ridge = draw(4, "The Windy Ridge", Sky.Noon, Idea.Wind, Idea.Zip, Idea.Palm) {
        seed = 123
        ledge("camp", -34, 10, 21); ledge("gap", 13, 15, 21); ledge("fang", 35, 32, 13); ledge("saddle", -21, 43, 10); ledge("summit", 24, 55, 7)
        peak(-21, 58, -11, -21, -9, 24); peak(25, 72, -10, 25, -8, 26); peak(4, 56, -11, 4, -9, 20)
        leg(0.62f, "gap"); leg(0.40f, "fang"); leg(0.78f, "saddle"); leg(0.62f, "summit")
        windy("camp-gap fang-saddle saddle-summit"); shut("gap-saddle fang-summit")
        find = Find("rope end", "summit"); diary = "His rope, cut. Something has gone wrong. Nobody said so."
    }
    val night = draw(5, "The Night Climb", Sky.Night, Idea.Night, Idea.Zip, Idea.Palm) {
        seed = 171
        ledge("camp", -33, 6, 21); ledge("porch", 13, 13, 21); ledge("step", 37, 25, 14); ledge("hook", 14, 40, 8); ledge("well", -17, 30, 19); ledge("chin", -37, 44, 12); ledge("tip", 3, 59, 5)
        peak(3, 72, -9, 3, -7, 26); peak(-34, 55, -8, -34, -6, 22); peak(26, 53, -9, 26, -7, 22)
        leg(0.58f, "porch"); leg(0.68f, "step hook"); leg(0.50f, "well"); leg(0.86f, "chin tip")
        zip("hook-well"); red("well-tip"); shut("porch-hook hook-tip")
        find = Find("lantern", "tip"); diary = "His lantern, still lit. He is out there in the dark."
    }
    val ice = draw(6, "The Icefall", Sky.Dawn, Idea.Ice, Idea.Zip, Idea.Palm) {
        seed = 29
        ledge("camp", -28, 8, 20); ice("ice1", 0, 16, 23); ledge("r1", 24, 30, 22); ice("ice2", 3, 35, 17); ice("ice3", -18, 35, 23); ice("icicle", 3, 59, 8)
        ledge("r2", -40, 53, 13); ice("ice4", -14, 55, 19); ice("ice5", 16, 54, 23); ledge("summit", 42, 52, 17)
        peak(-27, 58, -11, -25, -9, 24); peak(1, 57, -13, 1, -11, 24); peak(27, 65, -10, 27, -8, 24)
        leg(0.47f, "ice1 r1"); leg(0.46f, "ice2 ice3 r2"); leg(0.34f, "ice4 ice5 summit")
        wrong("ice3-icicle"); pays(2, "ice3 r2"); dear(1, "r1"); dear(2, "r2"); dear(3, "summit"); dear(3, "ice4 summit"); dear(3, "ice5 summit")
        find = Find("ski", "summit"); diary = "Half of Hob's ski. We did not say much."
    }
    val load = draw(7, "The Heavy Load", Sky.Dusk, Idea.Haul, Idea.Palm, Idea.Zip) {
        seed = 132
        ledge("camp", -30, 7, 19); ledge("stair", 7, 16, 22); ledge("lip", -12, 31, 13); ledge("knob", 2, 45, 16); ledge("gallery", 36, 46, 13); snow("window", -32, 50, 16); ledge("crown", -7, 59, 3); ledge("hearth", 36, 19, 17); ledge("den", 17, 33, 9)
        peak(-8, 67, -10, -8, -8, 24); peak(22, 30, -6, 20, -4, 24)
        leg(0.59f, "stair"); leg(0.45f, "lip", basket = true); leg(0.66f, "hearth"); leg(0.36f, "den"); leg(0.80f, "gallery crown")
        red("lip-crown"); shut("camp-lip den-crown"); pays(5, "knob crown"); zip("lip-hearth"); haul = Haul("lip", "camp")
        find = Find("campfire", "crown"); diary = "A fire, still warm. He is close. Bram filled the kettle."
    }
    val seventh = draw(8, "The Seventh Climber", Sky.Storm, *Idea.values()) {
        seed = 206
        ledge("camp", 6, 4, 20); ledge("hut", -41, 24, 23); ice("ice", -21, 32, 18); ledge("nook", -1, 29, 15); ledge("ridge", -30, 48, 9); ledge("summit", 21, 56, 8)
        peak(18, 76, -13, 18, -11, 26); peak(-30, 59, -8, -30, -6, 22); peak(-2, 57, -11, -2, -9, 22)
        leg(0.61f, "hut"); leg(0.34f, "ice nook", sky = Sky.Night); leg(1.13f, "ridge summit", basket = true, sky = Sky.Storm); leg(0.89f, "camp", flag = false, sky = Sky.Dawn)
        zip("summit-camp"); windy("camp-hut"); dear(2, "nook"); haul = Haul("ridge", "nook")
        find = Find("ski", "nook"); diary = "Found Hob. Very sorry about the ski. Seven for tea."
    }
    val all = listOf(first, down, hand, ridge, night, ice, load, seventh)
}
