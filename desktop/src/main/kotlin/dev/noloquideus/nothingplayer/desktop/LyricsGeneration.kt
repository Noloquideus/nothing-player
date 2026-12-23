package dev.noloquideus.nothingplayer.desktop

import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.coroutines.coroutineContext

enum class OfflineWhisperModel(val fileName:String,val bytes:Long,val sha256:String){
    TINY("ggml-tiny.bin",77691713,"be07e048e1e599ad46341c8d2a135645097a538221678b7acdd1b1919c6e1b21"),
    BASE("ggml-base.bin",147951465,"60ed5bc3dd14eea856493d334349b405782ddcaf0028d4b5df4088345fba2efe"),
    SMALL("ggml-small.bin",487601967,"1be3a9b2063867b937e64e2ec7483364a79917e157fa98c5d94b5c1fffea987b")
}
data class GeneratedLine(val startMs:Long,val endMs:Long,val text:String)
data class GeneratedLyrics(val lines:List<GeneratedLine>){
    val plain get()=lines.joinToString("\n"){it.text.trim()}
    val lrc get()=lines.joinToString("\n"){line->val ms=line.startMs.coerceAtLeast(0);"[%02d:%02d.%03d]%s".format(java.util.Locale.ROOT,ms/60000,(ms%60000)/1000,ms%1000,line.text.trim())}
}
object LyricsGeneration {
    private val http=OkHttpClient.Builder().connectTimeout(20,TimeUnit.SECONDS).readTimeout(3,TimeUnit.MINUTES).writeTimeout(3,TimeUnit.MINUTES).build()
    fun modelFile(store:LibraryStore,model:OfflineWhisperModel)=File(store.root,"whisper-models/"+model.fileName)
    fun installed(store:LibraryStore,model:OfflineWhisperModel)=modelFile(store,model).let{it.isFile&&it.length()==model.bytes}
    suspend fun downloadModel(store:LibraryStore,model:OfflineWhisperModel,progress:(Float)->Unit)=withContext(Dispatchers.IO){
        val target=modelFile(store,model);target.parentFile.mkdirs()
        if(installed(store,model)&&TrackImport.hash(target)==model.sha256)return@withContext
        val part=Files.createTempFile(target.parentFile.toPath(),model.name.lowercase(),".part").toFile()
        try{
            val url="https://huggingface.co/ggerganov/whisper.cpp/resolve/5359861c739e955e79d9a303bcbc70fb988958b1/"+model.fileName+"?download=true"
            http.newCall(Request.Builder().url(url).build()).execute().use{r->require(r.isSuccessful){"Model download HTTP "+r.code};val body=r.body?:error("Missing model data")
                body.byteStream().use{input->part.outputStream().use{out->val buffer=ByteArray(65536);var size=0L;while(true){coroutineContext.ensureActive();val n=input.read(buffer);if(n<0)break;size+=n;require(size<=model.bytes){"Unexpected model size"};out.write(buffer,0,n);progress(size.toFloat()/model.bytes)}}}
            }
            require(part.length()==model.bytes&&TrackImport.hash(part)==model.sha256){"Whisper model checksum mismatch"}
            try{Files.move(part.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE)}catch(_:java.nio.file.AtomicMoveNotSupportedException){Files.move(part.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING)}
        }finally{part.delete()}
    }
    suspend fun local(track:DesktopTrack,model:OfflineWhisperModel,store:LibraryStore):GeneratedLyrics=withContext(Dispatchers.IO){
        require(!track.remote&&File(track.address).isFile){"Local audio required"}
        val file=modelFile(store,model);require(installed(store,model)&&TrackImport.hash(file)==model.sha256){"Download and verify the selected model first"}
        val cli=File(DesktopRuntime.directory,"whisper/whisper-cli.exe");require(cli.isFile){"Whisper runtime is missing"}
        val wav=Files.createTempFile("nothing-whisper-",".wav").toFile()
        val out=File(wav.absolutePath+".json")
        val prefix=wav.absolutePath
        try{
            DesktopRuntime.run("ffmpeg",listOf("-nostdin","-v","error","-y","-i",track.address,"-vn","-ac","1","-ar","16000","-c:a","pcm_s16le",wav.absolutePath),300)
            val process=ProcessBuilder(cli.absolutePath,"-m",file.absolutePath,"-f",wav.absolutePath,"-l","auto","-t",Runtime.getRuntime().availableProcessors().coerceIn(2,8).toString(),"-oj","-of",prefix,"-ng").redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            try{val deadline=System.nanoTime()+TimeUnit.MINUTES.toNanos(30);while(!process.waitFor(250,TimeUnit.MILLISECONDS)){ensureActive();if(System.nanoTime()>deadline)error("Offline transcription timed out")};require(process.exitValue()==0){"Whisper failed to transcribe audio"}}finally{if(process.isAlive)process.destroyForcibly()}
            require(out.isFile&&out.length()<16_000_000){"Whisper did not return valid segments"}
            val root=Json.parseToJsonElement(out.readText()).jsonObject
            val lines=root["transcription"]?.jsonArray.orEmpty().mapNotNull{v->val j=v.jsonObject;val offsets=j["offsets"]?.jsonObject?:return@mapNotNull null;val from=offsets["from"]?.jsonPrimitive?.longOrNull?:return@mapNotNull null;val to=offsets["to"]?.jsonPrimitive?.longOrNull?:from;val text=j["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty();GeneratedLine(from,max(from,to),text).takeIf{text.isNotBlank()}}
            require(lines.isNotEmpty()){"No speech detected"}
            GeneratedLyrics(lines)
        }finally{wav.delete();out.delete()}
    }
    suspend fun groq(track:DesktopTrack,key:String):GeneratedLyrics=withContext(Dispatchers.IO){
        require(!track.remote&&File(track.address).isFile&&key.isNotBlank()){"Local audio and Groq key required"}
        val temp=Files.createTempFile("nothing-groq-",".mp3").toFile()
        try{
            DesktopRuntime.run("ffmpeg",listOf("-nostdin","-v","error","-y","-i",track.address,"-vn","-ac","1","-ar","16000","-b:a","64k",temp.absolutePath),300)
            require(temp.length() in 1..25L*1024*1024){"The transcription upload exceeds 25 MiB"}
            val body=MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart("file","audio.mp3",temp.asRequestBody("audio/mpeg".toMediaType())).addFormDataPart("model","whisper-large-v3-turbo").addFormDataPart("response_format","verbose_json").addFormDataPart("timestamp_granularities[]","segment").build()
            http.newCall(Request.Builder().url("https://api.groq.com/openai/v1/audio/transcriptions").header("Authorization","Bearer $key").post(body).build()).execute().use{r->
                require(r.isSuccessful){"Groq transcription HTTP "+r.code}
                val root=Json.parseToJsonElement(r.body?.string().orEmpty()).jsonObject
                val lines=root["segments"]?.jsonArray.orEmpty().mapNotNull{v->val j=v.jsonObject;val from=j["start"]?.jsonPrimitive?.doubleOrNull?:return@mapNotNull null;val to=j["end"]?.jsonPrimitive?.doubleOrNull?:from;val text=j["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty();GeneratedLine((from*1000).toLong(),(to*1000).toLong(),text).takeIf{text.isNotBlank()}}
                require(lines.isNotEmpty()){"No speech detected"}
                GeneratedLyrics(lines)
            }
        }finally{temp.delete()}
    }
}
