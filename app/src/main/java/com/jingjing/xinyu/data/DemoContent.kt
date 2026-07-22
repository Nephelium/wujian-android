package com.jingjing.xinyu.data

import com.jingjing.xinyu.domain.model.CalendarItem
import com.jingjing.xinyu.domain.model.DailyState
import com.jingjing.xinyu.domain.model.Entry
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.domain.model.BlockType
import com.jingjing.xinyu.domain.model.DocumentBlock
import com.jingjing.xinyu.domain.model.InlineMark
import com.jingjing.xinyu.domain.model.InlineMarkType
import com.jingjing.xinyu.domain.model.MemoryReference
import com.jingjing.xinyu.domain.model.RichDocument
import com.jingjing.xinyu.domain.model.RichDocumentCodec
import com.jingjing.xinyu.domain.model.StateSource
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object DemoContent {
    private val today = LocalDate.now()

    private val showcaseDocument = RichDocument(
        blocks = listOf(
            DocumentBlock(
                type = BlockType.BODY,
                text = "傍晚六点多，雨终于停了。我从图书馆出来，石板路还亮着，树叶上的水沿着叶尖一滴一滴落下来。空气里有潮湿的青草味，也有食堂晚饭刚刚散去的、很淡的甜香。",
                marks = listOf(InlineMark(0, 5, type = InlineMarkType.BOLD)),
            ),
            DocumentBlock(
                type = BlockType.BODY,
                text = "今天原本计划完成一组元音时长的统计、改完两页论文，再把明天讨论班要用的图重新导出。实际做到的只有其中一半。放在从前，我大概会一路数落自己；但今晚走在雨后的路上，我忽然觉得，那些没有完成的部分并没有追在身后，它们只是安静地留在明天。",
            ),
            DocumentBlock(
                type = BlockType.IMAGE,
                imagePath = "drawable://wujian_journal_showcase_01_campus",
                imageWidthFraction = 1f,
            ),
            DocumentBlock(type = BlockType.HEADING, text = "一、允许一天留下空白"),
            DocumentBlock(
                type = BlockType.BODY,
                text = "我一直很容易把计划表看成一张成绩单：完成的地方是对勾，没完成的地方像一道刺眼的红线。可真正生活在这张表格里的人，并不是一台只需要校准效率的机器。她会疲倦，会在一段代码前绕很久，也会因为窗外突然亮起来的晚霞停下几分钟。",
            ),
            DocumentBlock(
                type = BlockType.QUOTE,
                text = "空白不是失败留下的洞，而是一天为呼吸保留的位置。",
                marks = listOf(InlineMark(0, 22, colorArgb = 0xFF747BA8)),
            ),
            DocumentBlock(
                type = BlockType.BODY,
                text = "想到这里，肩膀好像真的松了一点。研究当然重要，但它不应该吞掉所有感受。那些看似无用的片刻——在屋檐下听雨、给朋友回一条很长的消息、认真吃完一碗热汤——也在构成我真正想保存的一天。",
            ),
            DocumentBlock(type = BlockType.DIVIDER),
            DocumentBlock(type = BlockType.HEADING, text = "二、把研究放回它应有的位置"),
            DocumentBlock(
                type = BlockType.BODY,
                text = "回到宿舍后，我重新打开电脑，没有继续追赶整张清单，只挑了最小的一件事：把异常值重新核对一遍。耳机里是熟悉的语音材料，屏幕上的波形一段段展开。奇怪的是，当我不再命令自己‘今晚必须全部做完’，注意力反而慢慢回来了。",
            ),
            DocumentBlock(
                type = BlockType.IMAGE,
                imagePath = "drawable://wujian_journal_showcase_02_desk",
                imageWidthFraction = 0.78f,
            ),
            DocumentBlock(
                type = BlockType.BODY,
                text = "我给明天留下了三个很小的路标。它们不是军令，只是清晨醒来以后可以依次看见的方向：",
            ),
            DocumentBlock(type = BlockType.CHECKLIST, text = "复核两组元音时长的异常值", checked = true),
            DocumentBlock(type = BlockType.CHECKLIST, text = "给声学分析图统一字号与配色"),
            DocumentBlock(type = BlockType.CHECKLIST, text = "午后用二十分钟整理讨论班提纲"),
            DocumentBlock(type = BlockType.HEADING, text = "三、今晚不必回答所有问题"),
            DocumentBlock(
                type = BlockType.BODY,
                text = "夜深以后，窗外又落了几滴雨。我没有突然变得自律，也没有找到一个能永久消除焦虑的方法。我只是比昨天更早一点发现：当心里很吵的时候，不一定要立刻说服自己，有时先给混乱一个名字，再陪它坐一会儿，就已经是在照顾自己。",
            ),
            DocumentBlock(
                type = BlockType.BODY,
                text = "慢不是停下，而是把脚步重新放回自己的节奏里。",
                marks = listOf(
                    InlineMark(0, 5, type = InlineMarkType.BOLD),
                    InlineMark(7, 25, type = InlineMarkType.ITALIC),
                ),
            ),
            DocumentBlock(
                type = BlockType.QUOTE,
                text = "如果明天仍然下雨，我就带上伞，照常走那条有树影的路。",
            ),
            DocumentBlock(
                type = BlockType.BODY,
                text = "写到这里，今晚可以结束了。没有被完成的事情会留到明天，而被认真感受过的这一刻，已经完整地属于今天。",
            ),
        ),
    )

    val showcaseEntry = Entry(
        id = "journal-showcase-051",
        kind = EntryKind.JOURNAL,
        title = "雨停以后，慢慢走回自己",
        plainText = showcaseDocument.plainText(),
        documentJson = RichDocumentCodec.encode(showcaseDocument),
        logicalDate = today,
        updatedAt = LocalDateTime.now().minusMinutes(5),
        tags = listOf("示例长文", "雨夜", "研究生活"),
    )

    val todayState = DailyState(
        date = today,
        mood = 1,
        energy = 3,
        stress = 2,
        social = 2,
        sleep = 3,
        source = StateSource.MIXED,
        confidence = 0.78f,
    )

    val entries = listOf(
        Entry(
            id = "journal-today",
            kind = EntryKind.JOURNAL,
            title = "雨停以后，空气里有一点甜",
            plainText = "晚上从图书馆出来时，地面还映着树影。论文没有按计划写完，但我似乎没有以前那么责怪自己了。",
            logicalDate = today,
            updatedAt = LocalDateTime.now().minusHours(1),
            tags = listOf("心情", "校园"),
        ),
        Entry(
            id = "note-research",
            kind = EntryKind.NOTE,
            title = "这周的研究线索",
            plainText = "重新检查元音时长的分组方式；周五前整理出一版声学分析图。",
            logicalDate = today.minusDays(1),
            updatedAt = LocalDateTime.now().minusDays(1),
            tags = listOf("研究", "待整理"),
        ),
        Entry(
            id = "idea-window",
            kind = EntryKind.IDEA,
            title = "一个关于窗的短篇",
            plainText = "每扇窗都保存着屋里的人不愿说出口的一句话。到了冬至，玻璃会替他们轻轻念出来。",
            logicalDate = today.minusDays(3),
            updatedAt = LocalDateTime.now().minusDays(3),
            tags = listOf("灵感", "写作"),
        ),
        Entry(
            id = "journal-week",
            kind = EntryKind.JOURNAL,
            title = "允许今天只完成一点点",
            plainText = "精力不够的时候，少做一点也不是背叛计划。慢下来以后，我反而看清了真正需要处理的部分。",
            logicalDate = today.minusDays(6),
            updatedAt = LocalDateTime.now().minusDays(6),
            tags = listOf("自我照顾"),
        ),
    )

    val memory = MemoryReference(
        entryId = "memory-last-year",
        title = "旧日回声",
        date = today.minusYears(1),
        excerpt = "我希望以后遇到混乱时，先照顾那个正在努力的自己。",
    )

    val nextEvent = CalendarItem(
        id = "event-meeting",
        title = "整理声学分析图",
        startsAt = LocalDateTime.of(today.plusDays(1), LocalTime.of(15, 0)),
        accent = 0xFF81998D,
    )

    fun stateFor(date: LocalDate): DailyState? {
        if (date == today) return todayState
        if (date.isAfter(today) || date.isBefore(today.minusDays(26))) return null
        if (date.dayOfMonth % 5 == 0) return null

        val seed = date.dayOfYear
        return DailyState(
            date = date,
            mood = (seed % 7) - 3,
            energy = 1 + (seed % 5),
            stress = seed % 6,
            social = (seed + 2) % 6,
            sleep = 1 + ((seed + 1) % 5),
            source = if (date == today) StateSource.MIXED else StateSource.SELF,
            confidence = if (date == today) 0.78f else null,
        )
    }
}
