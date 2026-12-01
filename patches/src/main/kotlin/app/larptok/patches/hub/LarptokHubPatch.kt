package app.larptok.patches.hub

import app.larptok.patches.shared.Constants.COMPATIBILITY_TIKTOK
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.getReference
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import org.w3c.dom.Element

private const val HUB = "Lapp/larptok/extension/hub/LarptokHub;"
private const val HUB_ACTIVITY = "app.larptok.extension.hub.LarptokHubActivity"
private const val HUB_TITLE = "Larptok Hub"
private const val RESTART_ACTIVITY = "app.larptok.extension.hub.RestartActivity"

/** Declares the Hub page, so it is our own activity instead of a borrowed TikTok one. */
private val larptokHubManifestPatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { xml ->
            val application = xml.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("Larptok Hub: the manifest has no <application>.")
            val activity = xml.createElement("activity")
            activity.setAttribute("android:name", HUB_ACTIVITY)
            activity.setAttribute("android:exported", "false")
            application.appendChild(activity)
            // Restarts TikTok from a process of its own (Hub: "Neu starten").
            val restart = xml.createElement("activity")
            restart.setAttribute("android:name", RESTART_ACTIVITY)
            restart.setAttribute("android:exported", "false")
            restart.setAttribute("android:process", ":larptok_restart")
            restart.setAttribute("android:theme", "@android:style/Theme.Translucent.NoTitleBar")
            restart.setAttribute("android:excludeFromRecents", "true")
            application.appendChild(restart)
        }
    }
}

@Suppress("unused")
val larptokHubPatch = bytecodePatch(
    name = "Larptok Hub",
    description = "Adds a Larptok Hub entry at the bottom of Settings and privacy. This app uses code from Morphe.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TIKTOK)
    dependsOn(larptokHubManifestPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // Title: the hidden row's state hard-codes "What's New".
        WhatsNewStateConstructorFingerprint.method.apply {
            val index = implementation!!.instructions.indexOfFirst {
                it.opcode == Opcode.CONST_STRING && it.getReference<StringReference>()?.string == WHATS_NEW_TITLE
            }
            if (index < 0) throw PatchException("Larptok Hub: \"$WHATS_NEW_TITLE\" not found in the row state.")
            val register = getInstruction<OneRegisterInstruction>(index).registerA
            replaceInstruction(index, "const-string v$register, \"$HUB_TITLE\"")
        }

        // Click: open the Hub instead of TikTok's internal What's New page.
        WhatsNewCellClickFingerprint.method.addInstructions(
            0,
            """
                invoke-static/range { p1 .. p1 }, $HUB->open(Landroid/content/Context;)V
                return-void
            """,
        )

        // Visibility: after every sort of the settings rows, move the row to the very bottom.
        // The reference Settings patch inserts at the same spot to put its row first; both
        // only rewrite the list register, so either order works.
        SettingsRowsFingerprint.method.apply {
            val sites = rowsSortIndices()
            sites.sortedDescending().forEach { sort ->
                val moveResult = getInstruction(sort + 1)
                if (moveResult.opcode != Opcode.MOVE_RESULT_OBJECT) {
                    throw PatchException("Larptok Hub: the settings rows sort at $sort has no move-result-object.")
                }
                val list = (moveResult as OneRegisterInstruction).registerA
                addInstructions(
                    sort + 2,
                    """
                        invoke-static/range { v$list .. v$list }, $HUB->appendHubRow(Ljava/util/List;)Ljava/util/List;
                        move-result-object v$list
                    """,
                )
            }
        }
    }
}
