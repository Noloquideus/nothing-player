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
            t.copy(address=folder+"/audio."+File(t.address).extension.lowercase(),cover=t.cover?.let{File(it).takeIf(File::isFile)}?.let{folder+"/cover.jpg"})
        }
        val manifest=lib.copy(tracks=entries,playlists=lib.playlists.map{p->p.copy(tracks=p.tracks.filter{it in safePaths})},prefs=lib.prefs.copy(firPath=null))
        ZipOutputStream(output.outputStream().buffered()).use{zip->
            zip.putNextEntry(ZipEntry("manifest.json"));zip.write(store.json.encodeToString(DesktopLibrary.serializer(),manifest).toByteArray());zip.closeEntry()
            for((i,track) in local.withIndex()){
                zip.putNextEntry(ZipEntry(entries[i].address));File(track.address).inputStream().use{it.copyTo(zip)};zip.closeEntry()
                val cover=entries[i].cover
                if(cover!=null){zip.putNextEntry(ZipEntry(cover));File(track.cover!!).inputStream().use{it.copyTo(zip)};zip.closeEntry()}
            }
        }
    }
    fun import(store:LibraryStore,input:File):Int{
        val dest=File(store.root,"restored/"+UUID.randomUUID()).apply{mkdirs()}
        var manifest:DesktopLibrary?=null
        var entries=0;var total=0L
        ZipInputStream(input.inputStream().buffered()).use{zip->
            while(true){
                val entry=zip.nextEntry?:break
                require(++entries<=40001){"Too many ZIP entries"}
                if(entry.name=="manifest.json"){
                    require(manifest==null){"Duplicate manifest"}
                    val bytes=zip.readNBytes(32_000_001)
                    require(bytes.size<=32_000_000)
                    manifest=store.json.decodeFromString<DesktopLibrary>(bytes.toString(Charsets.UTF_8))
                }else if(entry.name.matches(Regex("media/[a-f0-9-]{36}/(audio\\.[a-z0-9]{2,5}|cover\\.jpg)"))&&!entry.isDirectory){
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
            if(!t.address.matches(Regex("media/[a-f0-9-]{36}/audio\\.[a-z0-9]{2,5}")))return@mapNotNull null
            val audio=File(dest,t.address).canonicalFile
            if(!audio.isFile||!audio.toPath().startsWith(dest.canonicalFile.toPath()))return@mapNotNull null
            val artwork=t.cover?.takeIf{it.matches(Regex("media/[a-f0-9-]{36}/cover\\.jpg"))}?.let{File(dest,it)}?.takeIf(File::isFile)?.absolutePath
            t.copy(address=audio.absolutePath,cover=artwork,remote=false,radio=false,measurementHash=null,lufs=null,truePeak=null,dna=null)
        }
        store.update{local->local.copy(tracks=(local.tracks+restored).distinctBy{it.id},playlists=(local.playlists+library.playlists).distinctBy{it.id})}
        return restored.size
    }
}
