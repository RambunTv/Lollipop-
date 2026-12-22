package com.example.data

object SubtitleExporter {

    private fun srtTimestamp(seconds: Double): String {
        val totalMs = (seconds.coerceAtLeast(0.0) * 1000.0).toLong()
        val h = totalMs / 3_600_000
        val m = (totalMs % 3_600_000) / 60_000
        val s = (totalMs % 60_000) / 1000
        val ms = totalMs % 1000
        return "%02d:%02d:%02d,%03d".format(h, m, s, ms)
    }

    private fun vttTimestamp(seconds: Double): String =
        srtTimestamp(seconds).replace(',', '.')

    private fun assTimestamp(seconds: Double): String {
        val totalCs = (seconds.coerceAtLeast(0.0) * 100.0).toLong()
        val h = totalCs / 360_000
        val m = (totalCs % 360_000) / 6_000
        val s = (totalCs % 6_000) / 100
        val cs = totalCs % 100
        return "%d:%02d:%02d.%02d".format(h, m, s, cs)
    }

    fun export(project: VideoProject, format: SubtitleFormat): String = when (format) {
        SubtitleFormat.SRT -> buildSrt(project)
        SubtitleFormat.VTT -> buildVtt(project)
        SubtitleFormat.ASS -> buildAss(project)
    }

    private fun segmentLine(seg: SubtitleSegment, dual: Boolean): String {
        val primary = seg.translatedText.ifBlank { seg.originalText }
        return if (dual && seg.originalText.isNotBlank() && seg.translatedText.isNotBlank()) {
            "$primary\n${seg.originalText}"
        } else {
            primary
        }
    }

    fun buildSrt(project: VideoProject): String {
        if (project.segments.isEmpty()) return ""
        return buildString {
            project.segments.forEachIndexed { idx, seg ->
                appendLine(idx + 1)
                appendLine("${srtTimestamp(seg.startSec)} --> ${srtTimestamp(seg.endSec)}")
                appendLine(segmentLine(seg, project.dualSubtitle))
                appendLine()
            }
        }.trimEnd()
    }

    fun buildVtt(project: VideoProject): String = buildString {
        appendLine("WEBVTT")
        appendLine()
        project.segments.forEach { seg ->
            appendLine("${vttTimestamp(seg.startSec)} --> ${vttTimestamp(seg.endSec)}")
            appendLine("<v ${seg.speaker}>${segmentLine(seg, project.dualSubtitle)}")
            appendLine()
        }
    }.trimEnd()

    fun buildAss(project: VideoProject): String {
        val align = when (SubtitlePosition.fromWire(project.subtitlePosition)) {
            SubtitlePosition.BOTTOM -> 2
            SubtitlePosition.CENTER -> 5
            SubtitlePosition.TOP -> 8
        }
        return buildString {
            appendLine("[Script Info]")
            appendLine("Title: ${project.title}")
            appendLine("ScriptType: v4.00+")
            appendLine("PlayResX: 1920")
            appendLine("PlayResY: 1080")
            appendLine()
            appendLine("[V4+ Styles]")
            appendLine("Format: Name, Fontname, Fontsize, PrimaryColour, OutlineColour, BackColour, Bold, Alignment, MarginV")
            appendLine("Style: Default,Plus Jakarta Sans,${project.subtitleFontSize * 2},&H00FFFFFF,&H00101828,&H990A1628,0,$align,48")
            appendLine()
            appendLine("[Events]")
            appendLine("Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text")
            project.segments.forEach { seg ->
                val text = segmentLine(seg, project.dualSubtitle).replace("\n", "\\N")
                appendLine("Dialogue: 0,${assTimestamp(seg.startSec)},${assTimestamp(seg.endSec)},Default,${seg.speaker},0,0,0,,$text")
            }
        }.trimEnd()
    }

    fun buildProjectShareSummary(project: VideoProject): String = buildString {
        appendLine("Cap Cus Project: ${project.title}")
        appendLine("Bahasa: ${project.sourceLang} -> ${project.targetLang}")
        appendLine("Mode: ${TranslationMode.fromWire(project.mode).label} | Rasio: ${project.cropRatio} | Kualitas: ${project.exportQuality}")
        appendLine("Edit Video: Speed=${project.playbackSpeed}x, Rotasi=${project.rotationDeg}°, Flip=${if (project.flipHorizontal) "ON" else "OFF"}, CropZoom=${"%.1f".format(project.cropZoom)}x, Filter=${VideoFilterPreset.fromWire(project.filterPreset).label}, Transisi=${TransitionPreset.fromWire(project.transitionPreset).label}")
        appendLine("Opsi: Dubbing=${if (project.dubbingEnabled) "ON" else "OFF"}, Lip-Sync=${if (project.lipSyncEnabled) "ON" else "OFF"}, Voice Clone=${if (project.voiceCloneEnabled) "ON" else "OFF"}")
        if (project.chapters.isNotEmpty()) {
            appendLine("\nChapters:")
            project.chapters.forEach { ch ->
                appendLine("${formatTimecode(ch.startSec.toDouble())} - ${ch.title}")
            }
        }
        if (project.sharedNote.isNotBlank()) {
            appendLine("\nCatatan Tim: ${project.sharedNote}")
        }
        appendLine("\nSubtitle Preview (SRT):")
        appendLine(buildSrt(project).take(1200))
    }
}
