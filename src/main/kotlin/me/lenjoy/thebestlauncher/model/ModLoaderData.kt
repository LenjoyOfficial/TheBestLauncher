package me.lenjoy.thebestlauncher.model

import kotlinx.coroutines.sync.Semaphore

interface ModLoaderData {

    suspend fun downloadLibraries(downloader: Semaphore)

    fun getAllLibraries(): List<JarLibrary>

    fun getJVMArguments(): List<String>

    fun getLaunchArguments(): List<String>

    fun getMainClass(): String
}