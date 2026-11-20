package com.example.backup

import android.content.Context
import com.example.util.SecretPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class BackupSettingsStore(context: Context) {
    private val prefs=context.getSharedPreferences("cobalt_backup",Context.MODE_PRIVATE)
    private val secrets=SecretPreferences(prefs,"cobalt_backup")
    private val adapter=BackupRepository.moshi.adapter(BackupConfig::class.java)
    private val mutable=MutableStateFlow(prefs.getString("config",null)?.let { runCatching { adapter.fromJson(it) }.getOrNull() } ?: BackupConfig())
    val state=mutable.asStateFlow()
    @Synchronized fun save(config:BackupConfig) { check(prefs.edit().putString("config",adapter.toJson(config)).commit());mutable.value=config }
    fun key():ByteArray? = secrets.get("repository_key")?.let(BackupCrypto::decode)
    fun header():ByteArray? = prefs.getString("repository_header",null)?.toByteArray(Charsets.UTF_8)
    fun configure(id:String,key:ByteArray,header:ByteArray) {
        secrets.putAll(mapOf("repository_key" to BackupCrypto.encode(key)))
        check(prefs.edit().putString("repository_header",header.toString(Charsets.UTF_8)).commit())
        save(state.value.copy(repositoryId=id))
    }
    private fun credential(destination:BackupDestination)="cloud_"+BackupCrypto.sha("${destination.location}:${destination.username}".toByteArray())
    fun cloudPassword(destination:BackupDestination)=secrets.get(credential(destination)).orEmpty()
    fun cloudPassword(destination:BackupDestination,password:String){secrets.putAll(mapOf(credential(destination) to password))}
    fun forgetCloud(destination:BackupDestination){secrets.putAll(mapOf(credential(destination) to null))}
    fun markInterrupted(){ check(prefs.edit().putBoolean("running",true).commit()) }
    fun markFinished(){ check(prefs.edit().putBoolean("running",false).commit()) }
    fun interrupted()=prefs.getBoolean("running",false)
}
