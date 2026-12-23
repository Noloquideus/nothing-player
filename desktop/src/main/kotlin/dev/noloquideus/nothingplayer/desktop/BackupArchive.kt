package dev.noloquideus.nothingplayer.desktop

import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.serialization.json.Json

object BackupArchive {
    fun export(store:LibraryStore,output:File){
        val lib=store.state.value
        require(!output.exists() || output.isFile)
        val local=lib.tracks.filter{!it.remote&&File(it.address).isFile}
        val safePaths=local.associate{t->t.id to UUID.randomUUID().toString()}
        val entries=local.map{t->
            val folder="media/"+safePaths.getValue(t.id)
            t.copy(address=folder+"/audio."+File(t.address).extension.lowercase(),cover=t.cover?.let{File(it).takeIf(File::isFile)}?.let{folder+"/cover.jpg"},variants=t.variants.filter{File(it.address).isFile&&it.id.matches(Regex("[a-f0-9-]{36}"))}.map{v->v.copy(address=folder+"/variant_"+v.id+"."+File(v.address).extension.lowercase())})
        }
        val metadata=lib.tracks.filter{!it.remote&&!File(it.address).isFile}.map{it.copy(address="metadata:"+it.id,cover=null,variants=emptyList(),activeVariantId=null)}
        val fir=lib.prefs.firPath?.let(::File)?.takeIf{it.isFile&&it.extension.equals("wav",true)}
        val art=mutableMapOf<String,File>()
        fun portableArt(path:String?):String?=path?.let(::File)?.takeIf{it.isFile&&it.length()<=25_000_000}?.let{file->val key="art/"+UUID.randomUUID()+".jpg";art[key]=file;key}
        val manifest=lib.copy(tracks=entries+metadata,playlists=lib.playlists.map{p->p.copy(tracks=p.tracks.filter{it in safePaths||metadata.any{m->m.id==it}},cover=portableArt(p.cover))},artistCovers=lib.artistCovers.mapNotNull{(k,v)->portableArt(v)?.let{k to it}}.toMap(),prefs=lib.prefs.copy(firPath=fir?.let{"settings/impulse.wav"},autoBackupFolder=null,autoBackupEnabled=false))
        ZipOutputStream(output.outputStream().buffered()).use{zip->
            zip.putNextEntry(ZipEntry("manifest.json"));zip.write(store.json.encodeToString(DesktopLibrary.serializer(),manifest).toByteArray());zip.closeEntry()
            art.forEach{(key,file)->zip.putNextEntry(ZipEntry(key));file.inputStream().use{it.copyTo(zip)};zip.closeEntry()}
            if(fir!=null){zip.putNextEntry(ZipEntry("settings/impulse.wav"));fir.inputStream().use{it.copyTo(zip)};zip.closeEntry()}
            for((i,track) in local.withIndex()){
                zip.putNextEntry(ZipEntry(entries[i].address));File(track.address).inputStream().use{it.copyTo(zip)};zip.closeEntry()
                entries[i].variants.forEach{v->val original=track.variants.first{it.id==v.id};zip.putNextEntry(ZipEntry(v.address));File(original.address).inputStream().use{it.copyTo(zip)};zip.closeEntry()}
                val cover=entries[i].cover
                if(cover!=null){zip.putNextEntry(ZipEntry(cover));File(track.cover!!).inputStream().use{it.copyTo(zip)};zip.closeEntry()}
            }
        }
    }
    fun import(store:LibraryStore,input:File,restorePreferences:Boolean=false):Int{
        val dest=File(store.root,"restored/"+UUID.randomUUID()).apply{mkdirs()}
        var manifest:DesktopLibrary?=null
        var entries=0;var total=0L
        ZipInputStream(input.inputStream().buffered()).use{zip->
            while(true){
                val entry=zip.nextEntry?:break
                require(++entries<=100001){"Too many ZIP entries"}
                if(entry.name=="manifest.json"){
                    require(manifest==null){"Duplicate manifest"}
                    val bytes=zip.readNBytes(32_000_001)
                    require(bytes.size<=32_000_000)
                    manifest=store.json.decodeFromString<DesktopLibrary>(bytes.toString(Charsets.UTF_8))
                }else if((entry.name=="settings/impulse.wav"||entry.name.matches(Regex("art/[a-f0-9-]{36}\\.jpg"))||entry.name.matches(Regex("media/[a-f0-9-]{36}/(audio\\.[a-z0-9]{2,5}|cover\\.jpg|variant_[a-f0-9-]{36}\\.[a-z0-9]{2,5})")))&&!entry.isDirectory){
                    val f=File(dest,entry.name).canonicalFile
                    require(f.toPath().startsWith(dest.canonicalFile.toPath()))
                    require(!f.exists()){"Duplicate archive entry"}
                    f.parentFile.mkdirs()
                    f.outputStream().use{out->val buf=ByteArray(65536);while(true){val n=zip.read(buf);if(n<0)break;total+=n;require(total<=100L*1024*1024*1024){"Archive exceeds local restore limit"};out.write(buf,0,n)}}
                }else if(!entry.isDirectory)error("Unexpected archive entry")
                zip.closeEntry()
            }
        }
        val library=manifest?:error("Missing manifest")
        require(library.schema==1&&library.tracks.size<=20000)
        val restored=library.tracks.mapNotNull{t->
            if(t.address=="metadata:"+t.id)return@mapNotNull t.copy(cover=null,variants=emptyList(),activeVariantId=null)
            if(!t.address.matches(Regex("media/[a-f0-9-]{36}/audio\\.[a-z0-9]{2,5}")))return@mapNotNull null
            val audio=File(dest,t.address).canonicalFile
            if(!audio.isFile||!audio.toPath().startsWith(dest.canonicalFile.toPath()))return@mapNotNull null
            val artwork=t.cover?.takeIf{it.matches(Regex("media/[a-f0-9-]{36}/cover\\.jpg"))}?.let{File(dest,it)}?.takeIf(File::isFile)?.absolutePath
            val variants=t.variants.mapNotNull{v->if(!v.address.matches(Regex("media/[a-f0-9-]{36}/variant_[a-f0-9-]{36}\\.[a-z0-9]{2,5}")))return@mapNotNull null;val file=File(dest,v.address).canonicalFile;if(!file.isFile||!file.toPath().startsWith(dest.canonicalFile.toPath())||TrackImport.hash(file)!=v.hash)return@mapNotNull null;v.copy(address=file.absolutePath)}
            val hash=TrackImport.hash(audio);val valid=t.measurementHash==hash
            t.copy(address=audio.absolutePath,cover=artwork,remote=false,radio=false,variants=variants,activeVariantId=t.activeVariantId?.takeIf{id->variants.any{it.id==id}},measurementHash=t.measurementHash.takeIf{valid},lufs=t.lufs.takeIf{valid},truePeak=t.truePeak.takeIf{valid},dna=t.dna.takeIf{valid})
        }
        fun artwork(path:String?):String?=path?.takeIf{it.matches(Regex("art/[a-f0-9-]{36}\\.jpg"))}?.let{File(dest,it)}?.takeIf{it.isFile&&it.length()<=25_000_000}?.absolutePath
        val playlists=library.playlists.map{it.copy(cover=artwork(it.cover))}
        val artistCovers=library.artistCovers.mapNotNull{(k,v)->artwork(v)?.let{k to it}}.toMap()
        store.update{local->local.copy(tracks=(local.tracks+restored).distinctBy{it.id},playlists=(local.playlists+playlists).distinctBy{it.id},artistCovers=local.artistCovers+artistCovers,history=(local.history+library.history.filter{row->restored.any{it.id==row.id}}).distinctBy{it.date to it.id},prefs=if(restorePreferences)library.prefs.copy(endpoint=local.prefs.endpoint,deviceProfiles=local.prefs.deviceProfiles,activeDeviceProfile=local.prefs.activeDeviceProfile,firPath=File(dest,"settings/impulse.wav").takeIf{it.isFile&&runCatching{it.inputStream().use(dev.noloquideus.nothingplayer.equalizer.ConvolutionWav::read);true}.getOrDefault(false)}?.absolutePath?:local.prefs.firPath,lastTrack=local.prefs.lastTrack,lastPosition=local.prefs.lastPosition)else local.prefs)}
        return restored.size
    }
}
