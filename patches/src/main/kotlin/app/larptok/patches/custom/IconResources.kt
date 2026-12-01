package app.larptok.patches.custom

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

/**
 * One launcher icon. [background] is one color or two for a gradient; [glyph] colors TikTok's
 * note. The original keeps TikTok's own icon.
 */
private class IconVariant(val key: String, val background: List<String> = emptyList(), val glyph: String? = null)

/** Kept in step with IconSwitcher.KEYS in the extension. */
private val ICONS = listOf(
    IconVariant("original"),
    IconVariant("gold", listOf("#0B0B0B"), "#E8C26A"),
    IconVariant("white", listOf("#FFFFFF"), "#161823"),
    IconVariant("mono", listOf("#000000"), "#FFFFFF"),
    IconVariant("neon", listOf("#7B2FF7", "#F107A3"), "#FFFFFF"),
    IconVariant("ocean", listOf("#0F6FFF", "#22D3EE"), "#FFFFFF"),
    IconVariant("sunset", listOf("#FF5F6D", "#FFC371"), "#FFFFFF"),
    IconVariant("larptok", listOf("#25F4EE", "#FE2C55"), "#FFFFFF"),
)

private const val ALIAS_PREFIX = "app.larptok.icon."
private const val LAUNCHER_ALIAS = "com.ss.android.ugc.aweme.splash.SplashActivity"
private const val MAIN_ACTIVITY = "com.ss.android.ugc.aweme.main.MainActivity"
private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

private fun aliasName(key: String) = ALIAS_PREFIX + key.replaceFirstChar { it.uppercase() }

private fun Element.children(tag: String): List<Element> {
    val list = mutableListOf<Element>()
    val nodes = childNodes
    for (i in 0 until nodes.length) {
        val node = nodes.item(i)
        if (node is Element && node.tagName == tag) list += node
    }
    return list
}

private fun Element.hasChild(tag: String, name: String) =
    children(tag).any { it.getAttribute("android:name") == name }

/**
 * Larptok's launcher icons: one activity-alias per icon, all opening MainActivity. The Hub
 * enables one and disables the rest. TikTok's own launcher alias stays enabled, only without its
 * place in the launcher, so anything that starts it by name keeps working.
 */
internal val iconResourcePatch = resourcePatch {
    execute {
        decode("res/**")
        val res = get("res")
        var appIcon: String? = null

        document("AndroidManifest.xml").use { xml ->
            val application = xml.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("App icons: the manifest has no <application>.")
            appIcon = application.getAttribute("android:icon").takeIf { it.isNotEmpty() }
            val aliases = xml.getElementsByTagName("activity-alias")
            var launcher: Element? = null
            for (i in 0 until aliases.length) {
                val alias = aliases.item(i) as Element
                if (alias.getAttribute("android:name") == LAUNCHER_ALIAS) launcher = alias
            }
            launcher ?: throw PatchException("App icons: TikTok's launcher alias $LAUNCHER_ALIAS is missing.")
            launcher.children("intent-filter")
                .filter { it.hasChild("action", "android.intent.action.MAIN") && it.hasChild("category", "android.intent.category.LAUNCHER") }
                .forEach { launcher.removeChild(it) }

            ICONS.forEachIndexed { index, icon ->
                val alias = xml.createElement("activity-alias")
                alias.setAttribute("android:name", aliasName(icon.key))
                alias.setAttribute("android:targetActivity", MAIN_ACTIVITY)
                alias.setAttribute("android:exported", "true")
                alias.setAttribute("android:enabled", if (index == 0) "true" else "false")
                if (icon.glyph != null) {
                    alias.setAttribute("android:icon", "@mipmap/larptok_icon_${icon.key}")
                    alias.setAttribute("android:roundIcon", "@mipmap/larptok_icon_${icon.key}")
                }
                val filter = xml.createElement("intent-filter")
                val action = xml.createElement("action")
                action.setAttribute("android:name", "android.intent.action.MAIN")
                val category = xml.createElement("category")
                category.setAttribute("android:name", "android.intent.category.LAUNCHER")
                filter.appendChild(action)
                filter.appendChild(category)
                alias.appendChild(filter)
                application.appendChild(alias)
            }
        }

        // TikTok's note: the application icon's adaptive version names its foreground vector.
        val iconName = appIcon?.substringAfter("@mipmap/")
            ?: throw PatchException("App icons: the application has no @mipmap icon.")
        val adaptive = res.listFiles().orEmpty()
            .filter { it.isDirectory && it.name.startsWith("mipmap") }
            .map { File(it, "$iconName.xml") }
            .firstOrNull { it.isFile }
            ?: throw PatchException("App icons: TikTok's icon @mipmap/$iconName has no adaptive version.")
        val foregroundRef = readXml(adaptive).documentElement.children("foreground").firstOrNull()
            ?.getAttribute("android:drawable")?.substringAfter("@drawable/")
            ?: throw PatchException("App icons: TikTok's adaptive icon names no foreground drawable.")
        val foregroundFile = File(res, "drawable/$foregroundRef.xml").takeIf { it.isFile }
            ?: throw PatchException("App icons: the note drawable $foregroundRef is not a vector file.")
        val note = readXml(foregroundFile)

        ICONS.filter { it.glyph != null }.forEach { icon ->
            write(File(res, "drawable/larptok_icon_bg_${icon.key}.xml"), background(icon.background))
            write(File(res, "drawable/larptok_icon_fg_${icon.key}.xml"), glyph(note, icon.glyph!!))
            write(
                File(res, "mipmap-anydpi-v26/larptok_icon_${icon.key}.xml"),
                """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="$ANDROID_NS">
    <background android:drawable="@drawable/larptok_icon_bg_${icon.key}"/>
    <foreground android:drawable="@drawable/larptok_icon_fg_${icon.key}"/>
    <monochrome android:drawable="@drawable/larptok_icon_fg_${icon.key}"/>
</adaptive-icon>
""",
            )
            // Before Android 8 there are no adaptive icons: the same two layers, stacked.
            write(
                File(res, "mipmap/larptok_icon_${icon.key}.xml"),
                """<?xml version="1.0" encoding="utf-8"?>
<layer-list xmlns:android="$ANDROID_NS">
    <item android:drawable="@drawable/larptok_icon_bg_${icon.key}"/>
    <item android:drawable="@drawable/larptok_icon_fg_${icon.key}"/>
</layer-list>
""",
            )
        }
    }
}

private fun readXml(file: File) = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
    .newDocumentBuilder().parse(file)

private fun write(file: File, text: String) {
    file.parentFile.mkdirs()
    file.writeText(text)
}

private fun background(colors: List<String>): String {
    val fill = if (colors.size == 1) {
        """<solid android:color="${colors[0]}"/>"""
    } else {
        """<gradient android:angle="135" android:type="linear" android:startColor="${colors[0]}" android:endColor="${colors[1]}"/>"""
    }
    return """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="$ANDROID_NS" android:shape="rectangle">
    $fill
</shape>
"""
}

/**
 * TikTok's note vector in one [color]: only its white body is kept (the cyan and red offsets
 * would thicken a single-color note).
 */
private fun glyph(note: org.w3c.dom.Document, color: String): String {
    val copy = note.cloneNode(true) as org.w3c.dom.Document
    val root = copy.documentElement
    val paths = root.getElementsByTagName("path")
    val all = (0 until paths.length).map { paths.item(it) as Element }
    val white = all.filter { it.getAttribute("android:fillColor").lowercase() in setOf("#ffffffff", "#ffffff", "@android:color/white") }
    val keep = if (white.isNotEmpty()) white else all
    all.filter { it !in keep }.forEach { it.parentNode.removeChild(it) }
    keep.forEach { it.setAttribute("android:fillColor", color) }
    if (!root.hasAttribute("xmlns:android")) root.setAttribute("xmlns:android", ANDROID_NS)
    val out = java.io.StringWriter()
    TransformerFactory.newInstance().newTransformer().apply {
        setOutputProperty(OutputKeys.INDENT, "yes")
    }.transform(DOMSource(copy), StreamResult(out))
    return out.toString()
}
