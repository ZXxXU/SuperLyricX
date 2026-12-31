/*
 * This file is part of SuperLyricX.
 *
 * Copyright (C) 2026 HChenX
 *
 * SuperLyricX is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * SuperLyricX is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with SuperLyricX. If not, see <https://www.gnu.org/licenses/>.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.hchen.superlyricx.service.publisher

import android.content.Context
import android.content.ContextWrapper
import android.media.session.PlaybackState
import android.os.SystemClock
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricx.service.config.SlxLog
import io.github.proify.lyricon.lyric.model.LyricMetadata
import io.github.proify.lyricon.lyric.model.LyricWord
import io.github.proify.lyricon.lyric.model.RichLyricLine
import io.github.proify.lyricon.lyric.model.Song
import io.github.proify.lyricon.provider.LyriconFactory
import io.github.proify.lyricon.provider.LyriconProvider
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * 把 SuperLyricX 的歌词以词幕（Lyricon）标准 Provider 协议同步给词幕。
 *
 * 数据源仍是 [com.hchen.superlyricx.service.core.LyricRuntime]：SuperLyricApi 3.x/4.x 服务与
 * 帧广播保持不变，本类只是新增的第二个出口，词幕原版无需任何改动即可把 SuperLyricX
 * 识别为一个覆盖多个播放器的 Provider。
 *
 * 所有 Provider 命令都在单线程上串行执行：Binder 调用可能阻塞，不能落在 AMS 线程；
 * 串行也保证「先 setSong、再 setPlaybackState、最后 setPosition」的顺序。
 *
 * 依赖地址：
 * - Provider SDK：https://github.com/tomakino/lyricon-api
 * - 词幕：https://github.com/tomakino/lyricon
 */
class LyriconProviderPublisher(context: Context) {

    /**
     * system_server 的 Context 可能没有 Application（getApplicationContext() 返回 null），
     * 而词幕 SDK 在注册中心启动广播时会调用 context.applicationContext。用一个自引用的
     * ContextWrapper 兜底，既保留原 Context 的全部能力，也保证该调用永远非空。
     */
    private val appContext: Context = SelfApplicationContext(
        runCatching { context.applicationContext }.getOrNull() ?: context
    )

    /** 每个播放器一个 Provider，避免切换播放器时复用错误的身份。只在 [executor] 上访问。 */
    private val providers = HashMap<String, LyriconProvider>()

    /** 每个播放器最近一次因连接失效而重注册的时刻，用于节流。只在 [executor] 上访问。 */
    private val lastReactivateAt = HashMap<String, Long>()

    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "SLX-Lyricon").apply { isDaemon = true }
    }

    /**
     * 发布一首完整的歌词。
     *
     * @param packageName 播放器包名，作为词幕侧的身份依据
     * @param lyric       SuperLyricApi 4.0 歌词文档
     * @param positionMs  当前播放位置（已包含歌词偏移校准），毫秒
     * @param stateCode   发布时使用的播放状态码；暂停时传 PAUSED，避免词幕持续按 30 FPS 推算进度
     * @param speed       当前播放速度
     */
    fun publish(
        packageName: String,
        lyric: Lyric,
        positionMs: Long,
        stateCode: Int,
        speed: Float,
    ) {
        executor.execute {
            try {
                val provider = ensureActive(packageName, providerFor(packageName)) ?: return@execute
                val player = provider.player
                val safePosition = positionMs.coerceAtLeast(0L)

                // 词幕的活跃 Provider 由中心按“先到先得 + 播放抢占”选择。切换播放器时，
                // 旧播放器的会话可能还没来得及上报暂停；这里主动把它按成暂停，确保新
                // 播放器下一次 PLAYING 事件能抢占成功，而不是被旧的“正在播放”状态挡住。
                pauseOtherProviders(packageName)

                // setSong 在连接尚未建立时返回 false，但 SDK 的 ReplayingPlayer 已把整首歌词
                // 记进快照，连接建立后会由 autoSync 自动重放。因此这里不能提前返回：状态与
                // 位置同样要写进快照，否则重放出来的是一个没有进度信息的空壳。
                val delivered = player.setSong(lyric.toSong())
                // 暂停时如实上报 PAUSED，让词幕停止 30 FPS 的进度推算，降低后台功耗；
                // 切歌/切应用瞬间的 BUFFERING 在调用方映射为 PLAYING，避免状态栏被隐藏。
                player.setPlaybackState(
                    buildState(stateCode, safePosition, speed)
                )
                player.setPosition(safePosition)
                // 让词幕立刻执行一次 seekTo：刷新它的超时/显隐判定，并把进度对齐到当前值。
                player.seekTo(safePosition)
                if (!delivered) {
                    SlxLog.d(TAG, "song buffered for $packageName; replay on connect")
                }
            } catch (t: Throwable) {
                SlxLog.w(TAG, "publish failed for $packageName", t)
            }
        }
    }

    /**
     * 只同步播放状态与位置；歌词不变时不重复传输整首歌词。
     *
     * [stateCode] 保留系统 PlaybackState 的状态码：BUFFERING 会被词幕中心忽略（保持原有
     * 播放状态），不会像合成 PAUSED 那样把状态栏隐藏。只有 PLAYING 才会被词幕视为播放。
     */
    fun publishState(packageName: String, positionMs: Long, stateCode: Int, speed: Float) {
        executor.execute {
            try {
                val provider = providers[packageName] ?: return@execute
                val player = provider.player
                val safePosition = positionMs.coerceAtLeast(0L)
                player.setPlaybackState(buildState(stateCode, safePosition, speed))
                player.setPosition(safePosition)
            } catch (t: Throwable) {
                SlxLog.w(TAG, "state failed for $packageName", t)
            }
        }
    }

    /**
     * 通知词幕用户手动跳转到了 [positionMs]。
     *
     * 只更新状态驱动进度不会触发词幕的 onSeekTo；词幕状态栏的进度条拖动、超时刷新都依赖
     * onSeekTo。因此检测到进度跳变时必须显式调用 seekTo。
     */
    fun seek(packageName: String, positionMs: Long) {
        executor.execute {
            try {
                providers[packageName]?.player?.seekTo(positionMs.coerceAtLeast(0L))
            } catch (t: Throwable) {
                SlxLog.w(TAG, "seek failed for $packageName", t)
            }
        }
    }

    /**
     * 把指定 Provider 标记为暂停，不清理歌词。
     *
     * 用于 SuperLyricX 切换活跃播放器时：让词幕认为旧 Provider 已暂停，新的 PLAYING
     * 事件才能抢占活跃身份。
     */
    fun pause(packageName: String) {
        executor.execute {
            try {
                providers[packageName]?.player?.setPlaybackState(false)
            } catch (t: Throwable) {
                SlxLog.w(TAG, "pause failed for $packageName", t)
            }
        }
    }

    /**
     * 清空指定播放器的歌词。
     *
     * 清空歌词并暂停；不注销 Provider：同一播放器随后还会继续播放，保留连接可以避免反复
     * 注册。暂停是必要的：词幕按 isPlaying 判断活跃 Provider，只清歌词会留下一个
     * “正在播放但没有歌词”的旧来源，挡住后续播放器。
     */
    fun stop(packageName: String) {
        executor.execute {
            try {
                val player = providers[packageName]?.player ?: return@execute
                // 不能只清歌词：词幕的活跃 Provider 选择依赖 isPlaying。若只 setSong(null)，
                // 旧 Provider 仍被视为“正在播放”，会一直挡住新播放器的抢占，表现为切歌/
                // 切应用后状态栏不再显示歌词。因此先暂停，再清空歌曲。
                player.setPlaybackState(false)
                player.setSong(null)
            } catch (t: Throwable) {
                SlxLog.w(TAG, "stop failed for $packageName", t)
            }
        }
    }

    /**
     * 确保词幕与本 Provider 的连接仍然有效。
     *
     * isActive 只检查远端 Binder 是否存活；连接断开或中心重启后重新创建并注册，
     * 重注册带节流，避免 Binder 抖动时反复重连。
     */
    private fun ensureActive(packageName: String, provider: LyriconProvider?): LyriconProvider? {
        if (provider == null) return null
        val active = runCatching { provider.player.isActive }.getOrDefault(true)
        if (active) return provider

        val now = SystemClock.elapsedRealtime()
        if (now - (lastReactivateAt[packageName] ?: 0L) < REACTIVATE_INTERVAL_MS) return provider
        lastReactivateAt[packageName] = now

        SlxLog.i(TAG, "provider inactive for $packageName; re-registering")
        providers.remove(packageName)
        runCatching { provider.unregister() }.onFailure {
            SlxLog.w(TAG, "unregister failed for $packageName", it)
        }
        runCatching { provider.destroy() }.onFailure {
            SlxLog.w(TAG, "destroy failed for $packageName", it)
        }
        return providerFor(packageName)
    }

    private fun providerFor(packageName: String): LyriconProvider? {
        providers[packageName]?.let { return it }

        val provider = try {
            LyriconFactory.createProvider(
                context = appContext,
                providerPackageName = MODULE_PACKAGE,
                playerPackageName = packageName,
                // 当前进程是 system_server，不是音乐 App 本身；显式声明避免 SDK 读取到错误进程名
                processName = PROCESS_NAME,
            )
        } catch (t: Throwable) {
            SlxLog.w(TAG, "create failed for $packageName", t)
            return null
        }

        val registered = try {
            provider.register()
        } catch (t: Throwable) {
            SlxLog.w(TAG, "register threw for $packageName", t)
            false
        }
        if (!registered) {
            // 没装词幕、词幕未启用或版本不匹配：静默降级，v3/v4 服务不受影响
            SlxLog.w(TAG, "register failed for $packageName; Lyricon is unavailable")
            runCatching { provider.destroy() }.onFailure {
                SlxLog.w(TAG, "destroy failed for $packageName", it)
            }
            return null
        }

        // SuperLyricX 的歌词模型同时带翻译与注音，直接声明能力，避免词幕默认丢弃
        runCatching {
            provider.player.setDisplayTranslation(true)
            provider.player.setDisplayRoma(true)
        }.onFailure { SlxLog.w(TAG, "display flags failed for $packageName", it) }

        providers[packageName] = provider
        SlxLog.i(TAG, "registered provider for $packageName")
        return provider
    }

    private fun pauseOtherProviders(activePackage: String) {
        for ((otherPackage, otherProvider) in providers) {
            if (otherPackage == activePackage) continue
            runCatching { otherProvider.player.setPlaybackState(false) }
                .onFailure { SlxLog.w(TAG, "pause failed for $otherPackage", it) }
        }
    }

    private fun buildState(stateCode: Int, positionMs: Long, speed: Float): PlaybackState {
        val safeSpeed = if (speed.isFinite() && speed > 0f) speed else 1f
        val now = SystemClock.elapsedRealtime()
        return PlaybackState.Builder()
            .setState(stateCode, positionMs, safeSpeed, now)
            .build()
    }

    private fun Lyric.toSong(): Song = Song(
        id = id,
        name = title,
        artist = artist,
        duration = duration,
        metadata = album.takeIf { it.isNotBlank() }?.let {
            LyricMetadata(mapOf("album" to it))
        },
        lyrics = lines.map { line ->
            RichLyricLine(
                begin = line.start,
                end = line.end,
                duration = (line.end - line.start).coerceAtLeast(0L),
                text = line.text,
                words = line.words?.map { word ->
                    LyricWord(
                        begin = word.start,
                        end = word.end,
                        duration = (word.end - word.start).coerceAtLeast(0L),
                        text = word.text,
                    )
                },
                // SuperLyricX 的 translation 对应词幕的 translation，
                // phonetic（注音/罗马音）对应词幕的 roma
                translation = line.translation,
                roma = line.phonetic,
            )
        },
    )

    private class SelfApplicationContext(base: Context) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
    }

    private companion object {
        const val TAG = "SLX-Lyricon"

        /** 模块自身包名；system_server 的 context.packageName 是 android，不能直接用 */
        const val MODULE_PACKAGE = "com.hchen.superlyricx"

        const val PROCESS_NAME = "system_server"

        /** 同一播放器两次重连之间的最小间隔，防止 isActive 抖动导致反复重连 */
        const val REACTIVATE_INTERVAL_MS = 5000L
    }
}
