package dev.noloquideus.nothingplayer.desktop

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Flat Android backup folder: each audio file, its JSON/LRC/TXT/artwork and SHA-256 manifest. */
object AndroidBackup {
    private fun child(root:File,name:String):File {
        require(name.isNotBlank()&&name==File(name).name&&!name.contains('/')&&!name.contains('\\')&&name!="."&&name!=".."){"Unsafe backup filename"}
        val f=File(root,name).canonicalFile
        require(f.parentFile==root.canonicalFile){"Backup entry outside folder"}
        return f
    }
    private fun read(f:File):JSONObject {
        require(f.isFile&&f.length()<32_000_000){"Invalid metadata file"}
        return JSONObject(f.readText(Charsets.UTF_8).removePrefix("\uFEFF"))
    }
    fun verify(root:File):Boolean{
        val manifest=child(root,"backup-manifest.json")
        if(!manifest.exists())return false
        val files=read(manifest).getJSONArray("files")
        require(files.length()<=100000){"Too many backup files"}
        val seen=HashSet<String>()
        for(i in 0 until files.length()){
            val item=files.getJSONObject(i);val name=item.getString("name")
            require(seen.add(name.lowercase())){"Duplicate manifest name"}
            val f=child(root,name)
            require(f.isFile){"Missing "+name}
            val hash=item.getString("sha256")
            require(hash.matches(Regex("[a-fA-F0-9]{64}"))&&hash.equals(TrackImport.hash(f),true)){"Checksum mismatch: "+name}
            if(item.has("size"))require(f.length()==item.getLong("size")){"Size mismatch: "+name}
        }
        return true
    }
    fun export(store:LibraryStore,parent:File):File {
        require(parent.isDirectory)
        val root=File(parent,"Nothing Player backup "+System.currentTimeMillis())
        require(root.mkdir()){"Cannot create a new backup folder"}
        val ids=mutableMapOf<String,String>()
        val lib=store.state.value
        val used=HashSet<String>()
        for(t in lib.tracks.filter{!it.remote&&File(it.address).isFile}){
            val src=File(t.address);val hash=TrackImport.hash(src)
            if(hash in used){ids[t.id]=hash;continue}
            used+=hash
            val stem=(t.artist+" - "+t.title).replace(Regex("[^\\p{L}\\p{N} ._()-]"),"_").trim().trim('.').take(52).ifBlank{"Track"}+" ["+hash.take(16)+"]"
            val f=child(root,stem+"."+src.extension.lowercase());src.copyTo(f);require(TrackImport.hash(f)==hash)
            if(t.lyrics.isNotBlank())child(root,stem+".txt").writeText(t.lyrics)
            if(t.lrc.isNotBlank())child(root,stem+".lrc").writeText(t.lrc)
            t.cover?.let{File(it)}?.takeIf{it.isFile&&it.length()<25_000_000}?.copyTo(child(root,stem+".jpg"))
            child(root,stem+".json").writeText(JSONObject().put("schema",1).put("sha256",hash).put("title",t.title).put("artist",t.artist).put("album",t.album).put("lyrics",t.lyrics).put("lrc",t.lrc).put("favorite",false).put("eqGains",t.eq).put("crossfadeDurationMs",t.crossfadeOverride).put("progressBarStyle",t.progressOverride).put("glyphMode",t.glyphMode).put("glyphIntensity",t.glyphIntensity).toString())
            ids[t.id]=hash
        }
        val albums=JSONArray();lib.playlists.forEach{p->albums.put(JSONObject().put("title",p.name).put("tracks",JSONArray(p.tracks.mapNotNull(ids::get))))}
        child(root,"library.json").writeText(JSONObject().put("schema",2).put("albums",albums).put("metadataOnly",JSONArray()).toString())
        val days=JSONArray();lib.history.forEach{d->ids[d.id]?.let{hash->days.put(JSONObject().put("day",d.date).put("audioHash",hash).put("playedMs",d.milliseconds).put("playCount",d.starts))}}
        child(root,"listening-history.json").writeText(JSONObject().put("schema",1).put("days",days).toString())
        val files=JSONArray();root.listFiles().orEmpty().filter(File::isFile).forEach{f->files.put(JSONObject().put("name",f.name).put("size",f.length()).put("sha256",TrackImport.hash(f)))}
        child(root,"backup-manifest.json").writeText(JSONObject().put("schema",2).put("mode","full").put("createdAt",System.currentTimeMillis()).put("files",files).toString())
        check(verify(root))
        return root
    }
    fun import(store:LibraryStore,root:File):Int{
        val verified=verify(root)
        val known=store.state.value.tracks.filter{!it.remote&&File(it.address).isFile}.mapNotNull{t->runCatching{TrackImport.hash(File(t.address)) to t.id}.getOrNull()}.toMap().toMutableMap()
        val quick=child(root,"quick-library.json")
        if(quick.isFile){
            require(verified){"Metadata-only backup must have an integrity manifest"}
            val tracks=read(quick).getJSONArray("tracks")
            var n=0
            repeat(tracks.length()){i->
                val row=tracks.getJSONObject(i);val id=known[row.optString("audioHash")]?:return@repeat;val t=store.state.value.tracks.firstOrNull{it.id==id}?:return@repeat
                // Match by audio content, preserve existing customized labels and artwork.
                store.edit(t.copy(lyrics=t.lyrics.ifBlank{row.optString("lyrics")},lrc=t.lrc.ifBlank{row.optString("lyricsLrc")},eq=t.eq?:row.optString("eqGains").takeIf{it.isNotBlank()},glyphMode=t.glyphMode?:row.optString("glyphMode").takeIf{it.isNotBlank()},playCount=maxOf(t.playCount,row.optInt("playCount")),totalPlayedMs=maxOf(t.totalPlayedMs,row.optLong("totalPlayedMs"))));n++
            }
            return n
        }
        val dest=File(store.root,"android-import/"+UUID.randomUUID()).apply{mkdirs()}
        val files=root.listFiles().orEmpty().filter{it.isFile&&it.extension.lowercase() in TrackImport.extensions}
        require(files.size<=20000)
        val batch=mutableListOf<DesktopTrack>()
        for(src in files){
            val hash=TrackImport.hash(src);if(known.containsKey(hash))continue
            val folder=File(dest,UUID.randomUUID().toString()).apply{mkdirs()}
            val target=File(folder,"audio."+src.extension.lowercase());src.copyTo(target);check(TrackImport.hash(target)==hash)
            val stem=src.nameWithoutExtension
            for(ext in listOf("lrc","txt","jpg","png","webp")){
                val f=child(root,stem+"."+ext);if(f.isFile&&f.length()<=25_000_000)f.copyTo(File(folder,if(ext in listOf("lrc","txt"))"audio."+ext else "cover."+ext))
            }
            var t=TrackImport.probe(target,store)
            val metadata=child(root,stem+".json")
            if(metadata.isFile){
                val row=read(metadata)
                if(row.optString("sha256").equals(hash,true)){
                    t=t.copy(title=row.optString("title").ifBlank{t.title},artist=row.optString("artist").ifBlank{t.artist},album=row.optString("album").ifBlank{t.album},lyrics=row.optString("lyrics").ifBlank{t.lyrics},lrc=row.optString("lrc").ifBlank{t.lrc},eq=row.optString("eqGains").takeIf{it.isNotBlank()},crossfadeOverride=row.optLong("crossfadeDurationMs",-1).takeIf{it>=0},progressOverride=row.optString("progressBarStyle").takeIf{it.isNotBlank()},glyphMode=row.optString("glyphMode").takeIf{it.isNotBlank()},glyphIntensity=row.optDouble("glyphIntensity",Double.NaN).takeIf{it.isFinite()}?.toFloat())
                }
            }
            known[hash]=t.id;batch+=t
        }
        val lib=child(root,"library.json")
        val playlists=mutableListOf<DesktopPlaylist>()
        if(lib.isFile){
            val albums=read(lib).optJSONArray("albums")?:JSONArray()
            require(albums.length()<=20000)
            repeat(albums.length()){i->val a=albums.getJSONObject(i);val rows=a.getJSONArray("tracks");val tracks=(0 until rows.length()).mapNotNull{known[rows.optString(it)]}.distinct();if(tracks.isNotEmpty())playlists+=DesktopPlaylist(name=a.optString("title","Imported playlist"),tracks=tracks)}
        }
        store.update{local->local.copy(tracks=local.tracks+batch,playlists=(local.playlists+playlists).distinctBy{it.name to it.tracks})}
        return batch.size
    }
}
