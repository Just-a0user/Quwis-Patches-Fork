package app.noam.patches.chesscom.burnin

import app.morphe.patcher.patch.bytecodePatch
import app.noam.patches.chesscom.arrows.arrowsCorePatch
import app.noam.patches.chesscom.misc.settings.settingsPatch
import app.noam.patches.chesscom.shared.Constants
import app.noam.patches.chesscom.shared.markFeaturePatched

/** All of it happens in the extension; the board hooks are the ones the arrows use. */
@Suppress("unused")
val burnInPatch = bytecodePatch(
    name = "Burn-in protection",
    description = "In online games, pass and play and finished games, still parts of the screen fade out, the board colours change " +
        "slowly and Arrows and Clear get soft coloured edges. In Quwi's Patches → Burn-in protection.",
) {
    compatibleWith(Constants.COMPATIBILITY)

    dependsOn(settingsPatch, arrowsCorePatch)

    execute {
        markFeaturePatched("burnInPatched")
    }
}
