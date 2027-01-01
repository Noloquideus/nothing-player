package dev.noloquideus.nothingplayer.glyph

import kotlin.math.cos
import kotlin.math.sin

/** Original vector schematics, in phone-width units (body is 1 x 2.1).
 * Geometry is presentation-only; the array index remains the official SDK channel.
 */
data class GlyphPreviewPoint(val x: Float, val y: Float)
data class GlyphPreviewPath(val points: List<GlyphPreviewPoint>, val width: Float = .032f)
data class GlyphPreviewRect(val x: Float, val y: Float, val width: Float, val height: Float, val radius: Float)
data class GlyphPreviewLens(val x: Float, val y: Float, val radius: Float)
data class GlyphPreviewLayout(
    val lights: List<GlyphPreviewPath>,
    val camera: GlyphPreviewRect,
    val lenses: List<GlyphPreviewLens>,
    val panels: List<GlyphPreviewRect>,
    val accent: GlyphPreviewPoint? = null,
    val matrix: GlyphPreviewRect? = null,
)

object GlyphPreviewGeometry {
    const val BODY_HEIGHT = 2.1f
    private fun p(x:Float,y:Float) = GlyphPreviewPoint(x,y)
    private fun rect(x:Float,y:Float,w:Float,h:Float,r:Float=.06f) = GlyphPreviewRect(x,y,w,h,r)
    private fun lens(x:Float,y:Float,r:Float=.077f) = GlyphPreviewLens(x,y,r)
    private fun line(x1:Float,y1:Float,x2:Float,y2:Float,w:Float=.035f) = GlyphPreviewPath(listOf(p(x1,y1),p(x2,y2)),w)
    private fun dot(x:Float,y:Float,w:Float=.038f) = GlyphPreviewPath(listOf(p(x,y)),w)
    private fun arc(cx:Float,cy:Float,rx:Float,ry:Float,start:Float,end:Float,w:Float=.035f) =
        GlyphPreviewPath(List(13) { i ->
            val a = Math.toRadians((start+(end-start)*i/12f).toDouble())
            p(cx+rx*cos(a).toFloat(),cy+ry*sin(a).toFloat())
        },w)
    private fun arcParts(count:Int,cx:Float,cy:Float,rx:Float,ry:Float,start:Float,end:Float,w:Float=.032f) =
        List(count) { i -> arc(cx,cy,rx,ry,start+(end-start)*i/count,start+(end-start)*(i+1)/count,w) }
    private fun vertical(count:Int,x:Float,start:Float,end:Float,w:Float=.038f) =
        List(count) { i -> line(x,start+(end-start)*i/count,x,start+(end-start)*(i+1)/count,w) }
    private val coil = rect(.11f,.50f,.78f,1.05f,.38f)
    private val lower = rect(.13f,1.61f,.74f,.35f,.07f)
    private val sidePanels = listOf(rect(.10f,.92f,.30f,.98f),rect(.47f,.92f,.43f,.98f))
    private val oneCamera = rect(.085f,.075f,.22f,.40f,.105f)
    private val oneLenses = listOf(lens(.195f,.19f),lens(.195f,.36f))

    private val phone1 = GlyphPreviewLayout(
        lights = listOf(GlyphPreviewPath(listOf(p(.31f,.18f), p(.28f,.10f), p(.20f,.075f),p(.11f,.10f),p(.065f,.18f),p(.065f,.36f),p(.11f,.44f),p(.20f,.47f),p(.29f,.42f),p(.31f,.32f)),.045f),
            line(.67f,.36f,.88f,.13f,.043f)) +
            listOf(arc(.5f,1.02f,.43f,.54f,225f,320f),arc(.5f,1.02f,.43f,.54f,135f,225f),
                arc(.5f,1.02f,.43f,.54f,65f,135f),arc(.5f,1.02f,.43f,.54f,0f,65f)) +
            listOf(dot(.5f,2.00f,.044f)) + vertical(8,.50f,1.94f,1.70f),
        camera = oneCamera,lenses=oneLenses,panels=listOf(coil,lower,rect(.39f,.08f,.50f,.34f)),accent=p(.90f,.37f),
    )
    private val phone2 = GlyphPreviewLayout(
        lights = listOf(GlyphPreviewPath(listOf(p(.31f,.18f),p(.29f,.10f),p(.19f,.075f),p(.095f,.13f),p(.065f,.20f),p(.065f,.30f)),.043f),
            GlyphPreviewPath(listOf(p(.31f,.28f),p(.31f,.37f),p(.27f,.44f),p(.18f,.47f),p(.11f,.42f)),.043f),line(.67f,.36f,.88f,.13f,.043f)) +
            arcParts(16,.50f,1.02f,.43f,.53f,327f,261f) +
            listOf(arc(.50f,1.02f,.43f,.53f,222f,244f),line(.07f,.80f,.07f,1.04f),
                arc(.50f,1.02f,.43f,.53f,79f,138f),arc(.50f,1.02f,.43f,.53f,38f,68f),line(.93f,1.06f,.93f,1.27f)) +
            listOf(dot(.5f,2.00f,.044f)) + vertical(8,.50f,1.94f,1.71f),
        camera=oneCamera,lenses=oneLenses,panels=listOf(coil,lower,rect(.39f,.08f,.50f,.34f)),accent=p(.91f,.35f),
    )
    private fun twoA(plus:Boolean) = GlyphPreviewLayout(
        lights=arcParts(24,.5f,.47f,.405f,.40f,198f,249f,.028f) +
            listOf(line(.91f,.33f,.91f,.61f,.038f),arc(.5f,.47f,.405f,.40f,136f,153f,.038f)),
        camera=rect(.26f,.34f,.48f,.25f,.125f),lenses=listOf(lens(.39f,.465f),lens(.61f,.465f)),
        panels=listOf(rect(.145f,.07f,.71f,.81f,.35f),rect(.11f,.94f,.78f,1.04f,if(plus).16f else .24f)),accent=p(.89f,.86f),
    )
    private fun threeA(pro:Boolean) = GlyphPreviewLayout(
        lights=arcParts(20,.5f,.48f,.415f,.41f,198f,248f,.028f) +
            arcParts(11,.5f,.48f,.415f,.41f,-13f,30f,.032f) +
            arcParts(5,.5f,.48f,.415f,.41f,133f,156f,.034f),
        camera=if(pro)rect(.15f,.12f,.70f,.70f,.35f) else rect(.20f,.34f,.60f,.25f,.125f),
        lenses=if(pro)listOf(lens(.35f,.33f),lens(.35f,.53f),lens(.62f,.47f,.105f)) else listOf(lens(.32f,.465f),lens(.50f,.465f,.058f),lens(.68f,.465f)),
        panels=listOf(rect(.145f,.07f,.71f,.81f,.35f),rect(.12f,.94f,.76f,1.04f,.22f)),accent=p(.89f,.86f),
    )
    private fun bar(count:Int,proportions:Boolean) = GlyphPreviewLayout(
        lights=List(count){i -> dot(.88f,if (proportions) .25f+i*.052f else .27f+i*.060f,.045f)},
        camera=if(proportions)rect(.18f,.20f,.57f,.30f,.15f) else rect(.065f,.08f,.87f,.52f,.07f),
        lenses=if(proportions)listOf(lens(.30f,.35f),lens(.47f,.35f,.056f),lens(.64f,.35f)) else listOf(lens(.20f,.22f,.10f),lens(.20f,.46f,.10f)),
        panels=if(proportions)listOf(rect(.10f,.065f,.80f,.62f,.16f),rect(.12f,.76f,.76f,1.21f,.18f)) else listOf(rect(.08f,.07f,.84f,.55f,.09f),rect(.12f,.70f,.76f,1.27f,.05f)),
        accent=p(.88f,if(proportions).25f+count*.052f else .27f+count*.060f),
    )
    private val lite = GlyphPreviewLayout(listOf(dot(.87f,1.92f,.045f)), rect(.06f,.06f,.43f,.48f),
        listOf(lens(.15f,.18f,.095f),lens(.38f,.26f),lens(.15f,.43f,.095f)),
        listOf(rect(.28f,.36f,.60f,1.43f,.055f),rect(.09f,.64f,.14f,1.15f)),accent=p(.90f,.29f))
    private val phone3 = GlyphPreviewLayout(emptyList(),rect(.09f,.08f,.53f,.53f,.10f),
        listOf(lens(.20f,.19f,.10f),lens(.45f,.34f,.10f),lens(.20f,.46f,.10f)),sidePanels,
        accent=p(.90f,.76f),matrix=rect(.64f,.08f,.29f,.29f,.145f))
    private val fourPro = GlyphPreviewLayout(emptyList(),rect(.09f,.10f,.55f,.38f,.10f),
        listOf(lens(.22f,.23f,.09f),lens(.48f,.32f,.09f)),sidePanels,matrix=rect(.65f,.13f,.28f,.28f,.06f))
    private val layouts = mapOf(
        GlyphPhoneProfile.PHONE_1 to phone1, GlyphPhoneProfile.PHONE_2 to phone2,
        GlyphPhoneProfile.PHONE_2A to twoA(false), GlyphPhoneProfile.PHONE_2A_PLUS to twoA(true),
        GlyphPhoneProfile.PHONE_3A to threeA(false), GlyphPhoneProfile.PHONE_3A_PRO to threeA(true),
        GlyphPhoneProfile.PHONE_3A_LITE to lite,GlyphPhoneProfile.PHONE_3 to phone3,
        GlyphPhoneProfile.PHONE_4A to bar(6,true),GlyphPhoneProfile.PHONE_4B to bar(4,false),GlyphPhoneProfile.PHONE_4A_PRO to fourPro,
    )
    fun forProfile(profile:GlyphPhoneProfile):GlyphPreviewLayout = layouts.getValue(profile)
}
