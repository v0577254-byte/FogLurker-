package com.foglurker.world;

import com.foglurker.learning.PlayerBehaviorProfile;
import com.foglurker.util.Ver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The guide book "The Fog Lurker" by HIFI44_2: what it is, when it comes, the signs, the commands. Every player gets
 * one, once, the first time they play in a world with the mod; /foglurker guide give [player] gives another.
 * (The page on how to survive it is scribbled out: only a few words are left. The rest they find out.)
 */
public final class GuideBook {
    public static final String TITLE = "The Fog Lurker";
    public static final String AUTHOR = "HIFI44_2";

    /** The pages, as written by HIFI44_2 (a book page holds about 14 lines of 19 letters). */
    public static final List<String> PAGES = List.of(
            "THE FOG LURKER\n\nby HIFI44_2\n\nRead this before\nthe fog comes in.\n\nThank you for\nplaying!\n\n"
                    + "Lost this book?\n/foglurker guide\n give (player)",
            "WHAT IT IS\nSomething lives in\nthe fog. It copies\nanimals, mobs and\nyour friends, even\nhow they type.\n"
                    + "It watches first.\nSometimes it only\nwatches.\nSometimes it\ndoesn't.",
            "WHEN IT COMES\nFirst you get a\ngrace period.\nAfter that it can\ncome every 10 min,\nand on every other\nnight.\n"
                    + "In between: sounds,\nwhispers, books,\nknocking...\nIt is never gone.",
            // How to survive it: someone scribbled it out. Only a few words are left.
            "HOW TO SURVIVE\n#$@&% water $#@&\n  @#$ #&.\n$&@# #$&@ &@#$\n  #@ $&@#.\n#@&$ a bell.\n"
                    + "@# #$ &@#$&$ $#@,\n  $&@#& #$ @#$&.\n#& @$ $&@#&$ #$\n  &#@ $&@#&$...\ndon't look.",
            "SIGNS IT IS NEAR\n- a friend joins\n  who isn't online\n- a cow that stares\n  too long\n- a torch goes out\n"
                    + "- a book you never\n  wrote\n- \"Saving world...\"\n  but you didn't\n  save",
            "COMMANDS\n(everyone)\n/foglurker\n gracetimer\n/foglurker\n difficulty\n/foglurker fog\n/afk\n/fglurk optin\n"
                    + "/fglurk optout\n/fglurk\n chatlearning off",
            "COMMANDS (cheats)\n/foglurker spawn\n/foglurker spawn\n tree-hang\n/foglurker force\n attack|stalk|hide\n"
                    + "/foglurker force\n upright\n/foglurker despawn\n/foglurker endgrace\n/foglurker locate",
            "MORE (cheats)\n/foglurker force\n meet | tower\n stray | patrol\n saving-world\n window-face\n journal\n"
                    + "/foglurker\n naturalspawning\n/foglurker-macarena\n (trust me)",
            "MODES\nVery Easy, Easy,\nMedium, Hard,\nDeathwish.\nChange it with\n/foglurker\n difficulty.\n"
                    + "On Deathwish it\nmight want to talk.\nIt might mean it.\nIt might not.",
            "Thank you for\nplaying!\n\nSeriously.\n\nNow turn around.\n\n...\n\nDon't shit\nyourself.\n\n- HIFI44_2");

    private GuideBook() {
    }

    public static ItemStack create() {
        return Ver.writtenBook(TITLE, AUTHOR, PAGES);
    }

    /** Into their inventory (or at their feet if it is full). */
    public static void give(ServerPlayer p) {
        ItemStack book = create();
        if (!p.getInventory().add(book)) {
            p.drop(book, false);
        }
    }

    /** The first time they play in this world: once. @return whether it was given now */
    public static boolean giveOnce(ServerPlayer p, PlayerBehaviorProfile prof) {
        if (prof.omens.guideGiven || !p.isAlive()) {
            return false;
        }
        prof.omens.guideGiven = true;
        give(p);
        return true;
    }
}
