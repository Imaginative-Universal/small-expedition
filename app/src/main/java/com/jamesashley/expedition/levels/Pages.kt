package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*

/**
 * The eight expeditions, one page of design/levels/ each, numbers in centimetres as there. The numbers here and in the
 * pages' tables are the same; [Check] judges them (LevelsTest). `red`: must be too steep; `pays` and `dear`: other ways the
 * coil does and does not pay for.
 */
internal object Pages {
    val first = draw(1, "First Rope", Sky.Dawn) {
        seed = 193
        ledge("camp", -28, 6, 19); ledge("knee", 8, 14, 20); ledge("east", 33, 32, 11); ledge("shelf", -24, 29, 10); ledge("nose", -10, 42, 22); ledge("top", 0, 54, 5)
        peak(0, 58, -8, 0, -6, 36); peak(30, 34, -4, 32, -4, 18)
        leg(0.60f, "knee"); leg(1.00f, "east top")
        red("knee-top shelf-top"); shut("knee-nose"); pays(2, "shelf nose top")
        find = Find("mitten", "top"); diary = "Found Hob's mitten on the ridge. Still warm. We go on."
    }
    val down = draw(2, "The Long Way Down", Sky.Noon, Idea.Zip) {
        seed = 237
        ledge("camp", -30, 11, 17); ledge("perch", 15, 31, 23); ledge("meadow", 38, 10, 22); ledge("rib", 6, 33, 4); ledge("crown", 32, 50, 11); ledge("hollow", -36, 33, 23)
        peak(34, 60, -10, 30, -8, 24); peak(-30, 25, -10, -32, -8, 24)
        leg(0.66f, "perch"); leg(0.55f, "meadow"); leg(0.86f, "rib crown"); leg(0.86f, "hollow")
        zip("perch-meadow crown-hollow"); shut("perch-meadow meadow-crown")
        find = Find("campfire", "hollow"); diary = "His campfire is cold. He did not stop long."
    }
    val hand = draw(3, "A Helping Hand", Sky.Dusk, Idea.Palm, Idea.Zip) {
        seed = 303
        ledge("camp", -32, 12, 20); ledge("turret", 2, 18, 22); ledge("knob", 30, 30, 12); ledge("crown", 16, 56, 11); ledge("bracket", -14, 39, 18); ledge("bell", -31, 50, 22)
        peak(-32, 47, 2, -31, 3, 13); peak(0, 20, 8, 0, 6, 11); peak(22, 58, -5, 23, -2, 14)
        leg(0.05f, "turret"); leg(0.40f, "knob crown"); leg(0.25f, "bell")
        palm("camp-turret knob-crown crown-bell"); red("turret-bracket"); shut("knob-crown turret-crown")
        find = Find("mitten", "bell"); diary = "His other mitten. His hands will be cold. Hurry."
    }
    val ridge = draw(4, "The Windy Ridge", Sky.Noon, Idea.Wind, Idea.Zip, Idea.Palm) {
        seed = 123
        ledge("camp", -35, 14, 18); ledge("gap", 12, 15, 14); ledge("shelter", -9, 21, 10); ledge("fang", 32, 17, 14); ledge("notch", 11, 35, 2); ledge("saddle", -18, 41, 9)
        ledge("crest", -35, 54, 13); ledge("lee", 31, 37, 8); ledge("horn", 9, 53, 11); ledge("brow", -11, 59, 3); ledge("summit", 38, 54, 16)
        peak(-30, 23, -8, -28, -6, 15); peak(-7, 51, -11, -11, -9, 17); peak(36, 65, -9, 28, -7, 22)
        leg(0.74f, "gap"); leg(0.94f, "fang saddle"); leg(0.34f, "crest"); leg(0.81f, "lee"); leg(0.55f, "brow"); leg(0.61f, "summit")
        zip("crest-lee"); windy("camp-gap fang-saddle saddle-lee lee-brow brow-summit"); shut("gap-saddle gap-notch saddle-brow lee-summit"); pays(1, "shelter gap"); pays(2, "fang notch saddle"); pays(5, "horn brow"); pays(6, "horn summit")
        find = Find("rope end", "summit"); diary = "Hob cut his rope here. He was in a hurry."
    }
    val night = draw(5, "The Night Climb", Sky.Night, Idea.Night, Idea.Zip, Idea.Palm) {
        seed = 216
        ledge("camp", -31, 6, 20); ledge("porch", -3, 11, 22); ledge("step", 31, 21, 17); ledge("hollow", -2, 33, 3); ledge("gleam", 10, 31, 22); ledge("hook", 23, 37, 8)
        ledge("fang", 37, 52, 14); ledge("well", -16, 27, 20); ledge("chin", -38, 44, 11); ledge("tip", 11, 59, 4); ledge("cairn", 18, 54, 26)
        peak(-8, 43, -11, -6, -9, 32); peak(5, 70, -5, 13, -9, 20)
        leg(0.50f, "porch"); leg(1.24f, "step hollow hook"); leg(0.60f, "well"); leg(0.95f, "chin tip"); leg(0.52f, "fang"); leg(0.29f, "cairn")
        zip("hook-well tip-fang"); red("well-tip"); shut("hook-fang hook-tip step-hook porch-gleam gleam-tip"); pays(2, "step gleam hook")
        find = Find("lantern", "cairn"); diary = "Hob's lantern, still lit. He is climbing without it."
    }
    val ice = draw(6, "The Icefall", Sky.Dawn, Idea.Ice, Idea.Zip, Idea.Palm) {
        seed = 29
        ledge("camp", -28, 8, 18); ice("ice1", -2, 19, 23); ledge("r1", 24, 30, 20); ice("ice2", 4, 38, 21); ice("ice3", -19, 36, 23); ice("icicle", 2, 59, 6)
        ledge("r2", -38, 53, 12); ice("ice4", -14, 55, 19); ice("ice5", 16, 54, 23); ledge("summit", 35, 54, 11)
        peak(-28, 55, -12, -26, -10, 24); peak(2, 58, -14, 2, -12, 24); peak(28, 65, -9, 28, -7, 24)
        leg(0.46f, "ice1 r1"); leg(0.46f, "ice2 ice3 r2"); leg(0.34f, "ice4 ice5 summit")
        wrong("ice3-icicle"); pays(2, "ice3 r2"); dear(1, "r1"); dear(2, "r2"); dear(3, "summit"); dear(3, "ice4 summit"); dear(3, "ice5 summit")
        find = Find("ski", "summit"); diary = "Half of Hob's ski. We did not say anything."
    }
    val load = draw(7, "The Heavy Load", Sky.Dusk, Idea.Haul, Idea.Palm, Idea.Zip) {
        seed = 132
        ledge("camp", -30, 7, 18); ledge("stair", 6, 20, 22); ledge("lip", -12, 31, 12); ledge("knob", 6, 48, 19); ledge("gallery", 26, 48, 18); snow("window", -32, 50, 16); ledge("crown", -8, 59, 4); ledge("hearth", 35, 26, 17); ledge("den", 15, 34, 4)
        peak(-8, 68, -10, -8, -8, 24); peak(22, 30, -6, 20, -4, 24)
        leg(0.60f, "stair"); leg(0.45f, "lip", basket = true); leg(0.94f, "gallery crown"); leg(0.75f, "hearth"); leg(0.31f, "den")
        red("lip-crown"); shut("camp-lip"); pays(3, "knob crown"); zip("crown-hearth"); haul = Haul("lip", "camp")
        find = Find("campfire", "den"); diary = "His fire is still warm. Bram put the kettle on."
    }
    val seventh = draw(8, "The Seventh Climber", Sky.Storm, *Idea.values()) {
        seed = 206
        ledge("camp", -30, 6, 20); ledge("rib", -4, 19, 10); ledge("hut", 22, 28, 13); ice("ice", -7, 35, 24); ledge("nook", -32, 25, 11); ledge("ridge", 5, 48, 14); snow("cornice", 34, 44, 19); ledge("summit", 21, 56, 4)
        peak(-1, 52, -14, -1, -10, 38); peak(-26, 62, -10, -24, -8, 18); peak(36, 68, -10, 30, -8, 22)
        leg(0.65f, "hut"); leg(0.35f, "ice nook", sky = Sky.Night); leg(0.74f, "ridge summit", basket = true, sky = Sky.Storm); leg(1.04f, "camp", flag = false, sky = Sky.Dawn)
        zip("summit-camp"); windy("camp-hut"); pays(1, "rib hut"); dear(2, "nook"); haul = Haul("ridge", "nook")
        find = Find("ski", "nook"); diary = "Found Hob. Ski broken, cheeks red. Seven of us go home."
    }
    val all = listOf(first, down, hand, ridge, night, ice, load, seventh)
}
