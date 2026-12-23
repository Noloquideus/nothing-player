package dev.noloquideus.nothingplayer.desktop

import kotlinx.serialization.json.*
import java.io.File

data class PureFormat(val rate:Int,val channels:Int,val codec:String)
fun pureFormat(track:DesktopTrack):PureFormat {
    require(!track.remote&&File(track.address).isFile){"Pure Audio requires a local file"}
    val probe=Json.parseToJsonElement(DesktopRuntime.run("ffprobe",listOf("-v","error","-select_streams","a:0","-show_streams","-of","json",track.address))).jsonObject
    val stream=probe["streams"]!!.jsonArray.first().jsonObject
    val rate=stream["sample_rate"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()?:0
    val channels=stream["channels"]?.jsonPrimitive?.intOrNull?:0
    require(rate in 8000..192000&&channels in 1..2){"Exact 16-bit mono/stereo output is not available for this source"}
    return PureFormat(rate,channels,stream["codec_name"]?.jsonPrimitive?.contentOrNull.orEmpty())
}
