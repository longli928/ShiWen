package app.errang.com.poems.app.provider

import androidx.core.content.FileProvider

/**
 * 应用内 FileProvider（authorities = com.ShiWen.fileProvider，与原版一致，
 * 原位覆盖升级后 URI 权限不丢）。
 *
 * 原版为继承 FileProvider 的自定义类；M0 空壳直接等价继承，
 * 个性化逻辑（若原版有覆写）随 core 层翻译核实补齐。
 */
class MyProvider : FileProvider()
