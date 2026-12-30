package me.yuuhi39.shiika.data

import androidx.paging.PagingSource
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

private suspend fun PagingSource<Int, PoemSummary>.page(params: PagingSource.LoadParams<Int>) =
    when (val result = load(params)) {
        is PagingSource.LoadResult.Page -> result
        is PagingSource.LoadResult.Error -> throw result.throwable
        is PagingSource.LoadResult.Invalid -> error("Unexpected invalidation")
    }

internal suspend fun PagingSource<Int, PoemSummary>.rows(): List<PoemSummary> =
    buildList {
        var result = page(PagingSource.LoadParams.Refresh(null, 100, false))
        while (true) {
            addAll(result.data)
            val key = result.nextKey ?: break
            result = page(PagingSource.LoadParams.Append(key, 100, false))
        }
    }

class PoetryRepositoryTest {
    private val factory = DatabaseFactory(InstrumentationRegistry.getInstrumentation().targetContext)
    private val repo: PoetryRepository = LocalPoetryRepository(factory)
    private val autumn = "poem:tang:du_mu:qiu_xi"
    private val su = "author:song_north:su_shi"
    private val dongpo = "author:song:su_dong_po"
    private val moon = "poem:song_north:su_shi:shui_diao_ge_tou_ming_yue"
    private val dream = "cipai:ru_meng_ling"

    @After
    fun close() = factory.close()

    @Test fun publicDomainPrefacesAreOrderedAndSeparateFromPoemBodies() = runBlocking {
        val id = "poem:pre_qin:anonymous:tao_yao"
        val rows = repo.commentaries(id)
        assertEquals(listOf(CommentaryKind.TITLE_NOTE, CommentaryKind.COMMENTARY), rows.map { it.kind })
        assertEquals(listOf(0, 1), rows.map { it.sortOrder })
        assertTrue(rows.all { it.poemId == id && it.sourceWork == "毛诗序" && it.sourceAuthor == null })
        assertTrue(rows.last().contentTrad.contains("鰥民"))
        assertTrue(rows.last().contentSimp.contains("鳏民"))
        val detail = checkNotNull(repo.poemDetail(id))
        assertEquals(rows, detail.commentaries)
        assertFalse(detail.poem.contentSimp.contains("鳏民"))
        assertTrue(repo.commentaries("missing").isEmpty())
        assertTrue(repo.commentaries(autumn).isEmpty())
    }

    @Test fun annotatedEditionAndLiteraryCriticismFollowResolvedPoemIds() = runBlocking {
        val detail = checkNotNull(repo.poemDetail(moon))
        val (preface, criticism) = detail.commentaries
        assertEquals(2, detail.commentaries.size)
        assertEquals(CommentaryKind.TITLE_NOTE, preface.kind)
        assertEquals("东坡词", preface.sourceWork)
        assertEquals("宋·苏轼", preface.sourceAuthor)
        assertEquals(detail.poem.prefaceSimp, preface.contentSimp)
        assertEquals(detail.poem.prefaceTrad, preface.contentTrad)
        assertEquals(CommentaryKind.COMMENTARY, criticism.kind)
        assertEquals("词苑丛谈", criticism.sourceWork)
        assertEquals("清·徐釚", criticism.sourceAuthor)
        assertTrue(criticism.contentSimp.endsWith("快语也"))
        val tower = repo.commentaries("poem:tang:wang_zhi_huan:deng_guan_que_lou").single()
        assertEquals("御定全唐诗", tower.sourceWork)
        assertEquals("一作朱斌詩", tower.contentTrad)
        val spring = repo.searchSummaries("春怨", Scope.TITLE_ONLY).rows().filter { it.titleSimp == "春怨" }
        for (author in listOf("金昌绪", "刘方平")) {
            val poem = spring.single { it.authorNameSimp == author }
            assertEquals(author == "金昌绪", repo.commentaries(poem.id).any { it.sourceWork == "贵耳集" })
        }
    }

    @Test
    fun summaryProjectionAndAllScopes() = runBlocking {
        suspend fun hits(text: String, scope: Scope = Scope.ALL) = repo.searchSummaries(text, scope).rows()
        val row = hits("東坡居士").single()
        assertEquals(moon, row.id)
        assertEquals(su, row.authorId)
        assertEquals("苏轼", row.authorNameSimp)
        assertEquals("蘇軾", row.authorNameTrad)
        assertEquals("song_north", row.dynastyId)
        assertEquals("北宋", row.dynastyNameSimp)
        assertEquals("北宋", row.dynastyNameTrad)
        assertEquals("水调歌头·明月几时有", row.titleSimp)
        assertEquals("水調歌頭·明月幾時有", row.titleTrad)
        assertEquals("水调歌头", row.cipaiNameSimp)
        assertEquals("水調歌頭", row.cipaiNameTrad)
        assertEquals(FormCategory.CI, row.formCategory)
        assertTrue(row.firstLineSimp.startsWith("明月几时有"))
        assertTrue(row.firstLineTrad.startsWith("明月幾時有"))
        assertFalse(row.firstLineSimp.contains('\n'))
        assertTrue(row in hits("月"))
        assertEquals(row, hits("子瞻").single())
        assertEquals(row, hits("东坡乐府", Scope.COLLECTION).single())
        assertEquals(2, hits("全宋詞", Scope.COLLECTION).size)
        assertEquals(hits("鹳雀", Scope.TITLE_ONLY), hits("鸛雀", Scope.TITLE_ONLY))
        assertEquals("王之渙", hits("鹳雀", Scope.TITLE_ONLY).single().authorNameTrad)
        assertEquals(autumn, hits("臥看", Scope.CONTENT_ONLY).single().id)
        val han = hits("采莲", Scope.CONTENT_ONLY).single { it.titleSimp == "江南" }
        assertEquals("汉", han.dynastyNameSimp)
        assertEquals("漢", han.dynastyNameTrad)
        assertNull(han.cipaiNameTrad)
        assertTrue(hits("卧看", Scope.TITLE_ONLY).isEmpty())
        assertTrue(hits("秋夕", Scope.CONTENT_ONLY).isEmpty())
        assertTrue(hits("子瞻", Scope.COLLECTION).isEmpty())
        assertTrue(hits("。").isEmpty())
    }

    @Test
    fun curatedWorksMatchAcrossScriptsAndCollections() = runBlocking {
        val poem = repo.searchSummaries("床前明月光", Scope.CONTENT_ONLY).rows().single()
        assertEquals("静夜思", poem.titleSimp)
        assertEquals("靜夜思", poem.titleTrad)
        assertEquals("李白", poem.authorNameTrad)
        assertEquals(poem, repo.searchSummaries("靜夜思", Scope.TITLE_ONLY).rows().single())
        assertEquals(305, repo.searchSummaries("詩經", Scope.COLLECTION).rows().size)
        assertEquals(50, repo.browsePoems(PoemFilter(dynastyId = "modern_pre_1949")).rows().size)
        assertEquals("譚嗣同", repo.searchSummaries("山入潼關", Scope.CONTENT_ONLY).rows().single().authorNameTrad)
    }

    @Test
    fun featuredLinesWrapAndResolveBothScriptsFromTheOriginalWork() = runBlocking {
        val count = repo.featuredLineCount().toLong()
        assertEquals(8082L, count)
        assertEquals(repo.featuredLine(0), repo.featuredLine(count))
        assertEquals(repo.featuredLine(count - 1), repo.featuredLine(-1))
        assertEquals(repo.featuredLine(Math.floorMod(Long.MIN_VALUE, count)), repo.featuredLine(Long.MIN_VALUE))
        val lines = (0L..15L).map { checkNotNull(repo.featuredLine(it)) }
        assertEquals(lines.size, lines.distinctBy { it.id }.size)
        assertTrue(lines.any { it.titleSimp != it.titleTrad })
        assertTrue(lines.any { it.authorNameSimp != it.authorNameTrad })
        assertTrue(lines.any { it.dynastyNameSimp != it.dynastyNameTrad })
        for (line in lines) {
            val detail = checkNotNull(repo.poemDetail(line.poemId))
            assertEquals(detail.author.id, line.authorId)
            assertEquals(detail.author.nameSimp, line.authorNameSimp)
            assertEquals(detail.author.nameTrad, line.authorNameTrad)
            assertEquals(detail.dynasty.nameSimp, line.dynastyNameSimp)
            assertEquals(detail.dynasty.nameTrad, line.dynastyNameTrad)
            assertEquals(detail.poem.titleSimp, line.titleSimp)
            assertEquals(detail.poem.titleTrad, line.titleTrad)
            assertTrue(line.textSimp in detail.poem.contentSimp)
            assertTrue(line.textTrad in detail.poem.contentTrad)
        }
    }

    @Test
    fun dynastyAndAuthorCountsUseTheirOwnDynasties() = runBlocking {
        val dynasties = repo.listDynasties()
        assertEquals(dynasties.sortedBy { it.sortOrder }, dynasties)
        val song = dynasties.single { it.id == "song" }
        val rows = repo.browsePoems(PoemFilter(dynastyId = song.id)).rows()
        assertEquals(172, song.poemCount)
        assertEquals(song.poemCount, rows.size)
        assertTrue(rows.map { it.authorNameSimp }.containsAll(listOf("苏轼", "李清照", "辛弃疾")))
        for (dynasty in dynasties) {
            assertEquals(dynasty.poemCount, repo.browsePoems(PoemFilter(dynastyId = dynasty.id)).rows().size)
        }
        val authors = repo.listAuthors("song")
        assertEquals(22, authors.size)
        assertEquals(authors, repo.listAuthors("song_north") + repo.listAuthors("song_south"))
        val dongpo = authors.single { it.id == su }
        val li = authors.single { it.nameSimp == "李清照" }
        assertEquals("苏轼", dongpo.nameSimp)
        assertEquals("蘇軾", dongpo.nameTrad)
        assertEquals("北宋·南宋", li.dynastySpan)
        assertEquals("南宋", li.primaryDynastyNameTrad)
        assertEquals("song_south", li.primaryDynastyId)
        assertEquals(repo.listAuthors().sumOf { it.poemCount }, repo.browsePoems(PoemFilter()).rows().size)
        assertTrue(repo.listAuthors("unknown").isEmpty())
    }

    @Test
    fun categoryCountsAndCombinedFilters() = runBlocking {
        val forms = repo.listFormCategories().associate { it.formCategory to it.poemCount }
        assertEquals(mapOf(FormCategory.SHI to 698, FormCategory.CI to 713, FormCategory.QU to 3), forms)
        val collections = repo.listCollections()
        val song = collections.single { it.nameSimp == "全宋词" }
        assertEquals("全宋詞", song.nameTrad)
        assertEquals(2, song.poemCount)
        assertEquals(song.poemCount, repo.browsePoems(PoemFilter(collectionId = song.id)).rows().size)
        val filter = PoemFilter(
            dynastyId = "song", formCategory = FormCategory.CI, subgenre = "CI",
            cipaiId = "cipai:shui_diao_ge_tou", collectionId = song.id, authorId = dongpo,
        )
        assertEquals(moon, repo.browsePoems(filter).rows().single().id)
        assertEquals(repo.browsePoems(filter.copy(authorId = su)).rows(), repo.browsePoems(filter).rows())
        for (incompatible in listOf(
            filter.copy(dynastyId = "tang"), filter.copy(formCategory = FormCategory.QU),
            filter.copy(subgenre = "QIJUE"), filter.copy(cipaiId = dream),
            filter.copy(collectionId = "missing"), filter.copy(authorId = "missing"),
        )) {
            assertTrue(repo.browsePoems(incompatible).rows().isEmpty())
        }
        assertEquals(autumn, repo.browsePoems(PoemFilter(dynastyId = "tang", subgenre = "QIJUE")).rows().single { it.titleSimp == "秋夕" }.id)
    }

    @Test
    fun paginationHasStableOrderWithoutCollectionDuplicates() = runBlocking {
        val order = repo.listDynasties().associate { it.id to it.sortOrder }
        val source = repo.browsePoems(PoemFilter())
        val rows = mutableListOf<PoemSummary>()
        var page = source.page(PagingSource.LoadParams.Refresh(null, 3, false))
        while (true) {
            rows += page.data
            val key = page.nextKey ?: break
            page = source.page(PagingSource.LoadParams.Append(key, 3, false))
        }
        assertEquals(1414, rows.size)
        assertEquals(rows.size, rows.map { it.id }.distinct().size)
        assertEquals(rows.sortedWith(compareBy({ order.getValue(it.dynastyId) }, { it.id })), rows)
    }

    @Test
    fun redirectedAuthorDetailAndBrowseAgree() = runBlocking {
        val detail = checkNotNull(repo.authorDetail(dongpo))
        assertEquals(su, detail.author.id)
        assertEquals("song_north", detail.primaryDynasty.id)
        assertEquals(setOf("东坡", "东坡居士", "子瞻"), detail.aliases.map { it.aliasSimp }.toSet())
        assertEquals(detail, repo.authorDetail(su))
        val results = repo.browsePoems(PoemFilter(authorId = dongpo)).rows()
        assertEquals(detail.poemCount, results.size)
        assertEquals(moon, results.single().id)
        assertNull(repo.authorDetail(autumn + "_old"))
    }

    @Test
    fun redirectedPoemAggregatesTwoCollectionsAndThreeOrderedVariants() = runBlocking {
        val detail = checkNotNull(repo.poemDetail(autumn + "_old"))
        assertEquals(autumn, detail.poem.id)
        assertEquals("杜牧", detail.author.nameSimp)
        assertEquals("唐", detail.dynasty.nameTrad)
        assertNull(detail.cipai)
        assertTrue(detail.chenziSpans.isEmpty())
        assertEquals(setOf("全唐诗", "唐诗三百首"), detail.collections.map { it.collection.nameSimp }.toSet())
        assertEquals(listOf("银", "天阶", "卧"), detail.variants.map { it.baseText })
        assertEquals(Granularity.NOTE_ONLY, detail.variants.first().granularity)
        for (reading in detail.variants.drop(1)) {
            assertEquals(Granularity.INLINE, reading.granularity)
            val paragraph = detail.poem.contentSimp.lines()[reading.paragraphIndex!!]
            assertEquals(reading.baseText, paragraph.substring(reading.startOffset!!, reading.endOffset!!))
        }
        val ci = checkNotNull(repo.poemDetail(moon))
        assertEquals("水調歌頭", ci.cipai?.canonicalNameTrad)
        assertEquals("苏轼词集", ci.collections.single { it.collection.nameSimp == "东坡乐府" }.note)
        assertNull(repo.poemDetail("missing"))
    }

    @Test
    fun chenZiSpansAreParsedAsUtf16Offsets() = runBlocking {
        val detail = checkNotNull(repo.poemDetail("poem:yuan:guan_han_qing:si_kuai_yu_xian_shi_1"))
        assertEquals(listOf(ChenziSpan(0, 9, 10), ChenziSpan(0, 12, 13)), detail.chenziSpans)
        for (span in detail.chenziSpans) {
            val line = detail.poem.contentSimp.lines()[span.paragraphIndex]
            assertEquals("时", line.substring(span.startOffset, span.endOffset))
        }
        assertTrue(detail.variants.isEmpty())
    }

    @Test
    fun cipaiDirectoryAndPatternDetailAgree() = runBlocking {
        val entries = repo.listCipai()
        val entry = entries.single { it.id == dream }
        assertEquals("如梦令", entry.canonicalNameSimp)
        assertEquals("如夢令", entry.canonicalNameTrad)
        assertEquals(setOf("忆仙姿", "宴桃源"), entry.aliases.map { it.aliasSimp }.toSet())
        val detail = checkNotNull(repo.cipaiDetail(dream))
        assertEquals(dream, detail.cipai.id)
        assertEquals(entry.aliases.toSet(), detail.aliases.toSet())
        assertEquals(1, detail.poemCount)
        assertEquals(entry.poemCount, detail.poemCount)
        val longpu = detail.patterns.single { it.source == PatternSource.LONGPU }
        assertEquals(33, longpu.charCount)
        assertEquals("定格", longpu.variantName)
        val qinding = detail.patterns.filter { it.source == PatternSource.QINDING }
        assertEquals(6, qinding.size)
        assertEquals(33, qinding.single { it.variantName == "正体·后唐庄宗" }.charCount)
        assertTrue(qinding.any { it.charCount == 66 && "||" in it.patternText })
        for (pattern in qinding) {
            assertEquals(pattern.charCount, pattern.patternText.count { it in "平仄中" })
        }
        assertEquals("李清照", repo.browsePoems(PoemFilter(cipaiId = dream)).rows().single().authorNameSimp)
        assertNull(repo.cipaiDetail("missing"))
    }
}
