package com.vidlingo.core.mastery

import com.vidlingo.core.text.EnglishTokenizer

/**
 * v3.4.1 轻量查词浮层的数据模型：即点即译，全部来自本地（缓存 / 内置词典 / CEFR 词表），
 * 不触发网络请求。完整 AI 分析仍由「详情」按钮进入原有链路。
 */
data class QuickGloss(
    val word: String,
    val normalized: String,
    val ipa: String,
    val meaning: String,
    val level: CefrLevel?,
    val source: Source,
    /** 当前字幕的中文语境，浮层以一行小字展示，帮助理解"当前语境下的中文释义"。 */
    val contextZh: String = "",
) {
    enum class Source { CACHED, LOCAL_DICTIONARY, CEFR_LEVEL, UNKNOWN }

    val hasLocalMeaning: Boolean get() = source != Source.UNKNOWN
}

/**
 * 纯逻辑解析器，方便 JVM 单测；Android 侧由仓储注入缓存释义与 CEFR 查表函数。
 */
object QuickGlossPolicy {
    data class CachedDefinition(
        val word: String,
        val meaning: String,
        val ipa: String = "",
        val pos: String = "",
    )

    /**
     * 优先级：最近一次句级分析缓存（语境释义） > 内置基础词典 > CEFR 等级兜底 > 未知。
     * 音标独立兜底：缓存没带音标时仍可从内置词典补齐。
     */
    fun resolve(
        word: String,
        cached: CachedDefinition? = null,
        levelOf: (String) -> CefrLevel? = { null },
        contextZh: String = "",
    ): QuickGloss {
        val normalized = EnglishTokenizer.normalize(word)
        val keys = EnglishTokenizer.candidates(word)
        val dictIpa = keys.firstNotNullOfOrNull { LOCAL_DICTIONARY[it]?.ipa }.orEmpty()
        val level = keys.firstNotNullOfOrNull { levelOf(it) }

        if (cached != null && cached.meaning.isNotBlank()) {
            return QuickGloss(
                word = word,
                normalized = normalized,
                ipa = cached.ipa.ifBlank { dictIpa },
                meaning = cached.meaning,
                level = level,
                source = QuickGloss.Source.CACHED,
                contextZh = contextZh,
            )
        }
        val entry = keys.firstNotNullOfOrNull { LOCAL_DICTIONARY[it] }
        if (entry != null) {
            return QuickGloss(
                word = word,
                normalized = normalized,
                ipa = entry.ipa,
                meaning = entry.meaning,
                level = level,
                source = QuickGloss.Source.LOCAL_DICTIONARY,
                contextZh = contextZh,
            )
        }
        val fallback = level?.let {
            QuickGloss(
                word = word,
                normalized = normalized,
                ipa = "",
                meaning = "CEFR ${it.name} 等级词（本地基础释义，点「详情」看完整解释）",
                level = it,
                source = QuickGloss.Source.CEFR_LEVEL,
                contextZh = contextZh,
            )
        } ?: QuickGloss(
            word = word,
            normalized = normalized,
            ipa = "",
            meaning = "暂无本地释义，点「详情」联网查询",
            level = null,
            source = QuickGloss.Source.UNKNOWN,
            contextZh = contextZh,
        )
        return fallback
    }

    private data class Entry(val ipa: String, val meaning: String)

    /** 内置高频词基础释义（音标为英式IPA）；不编造冷僻词，未收录词走 CEFR/未知兜底。 */
    private val LOCAL_DICTIONARY: Map<String, Entry> = buildMap {
        fun put(word: String, ipa: String, meaning: String) {
            put(word, Entry(ipa, meaning))
        }
        // 功能词
        put("the", "/ðə/", "定冠词；这，那")
        put("a", "/ə/", "一个")
        put("an", "/ən/", "一个")
        put("and", "/ænd/", "和；并且")
        put("or", "/ɔːr/", "或者")
        put("but", "/bʌt/", "但是")
        put("of", "/ɒv/", "……的")
        put("to", "/tuː/", "到；向")
        put("in", "/ɪn/", "在……里")
        put("on", "/ɒn/", "在……上")
        put("at", "/æt/", "在（某处/某时）")
        put("by", "/baɪ/", "被；通过；靠近")
        put("for", "/fɔːr/", "为了；给")
        put("with", "/wɪð/", "和；带有")
        put("from", "/frɒm/", "从；来自")
        put("into", "/ˈɪntuː/", "进入")
        put("about", "/əˈbaʊt/", "关于")
        put("over", "/ˈəʊvər/", "在……上方；结束")
        put("after", "/ˈɑːftər/", "在……之后")
        put("than", "/ðæn/", "比")
        put("then", "/ðen/", "然后")
        put("if", "/ɪf/", "如果")
        put("so", "/səʊ/", "所以；如此")
        put("not", "/nɒt/", "不；没有")
        put("no", "/nəʊ/", "不；没有")
        put("up", "/ʌp/", "向上")
        put("out", "/aʊt/", "出；外面")
        put("back", "/bæk/", "后面；返回")
        put("here", "/hɪər/", "这里")
        put("there", "/ðeər/", "那里")
        put("this", "/ðɪs/", "这个")
        put("that", "/ðæt/", "那个；引导从句")
        put("these", "/ðiːz/", "这些")
        put("those", "/ðəʊz/", "那些")
        put("which", "/wɪtʃ/", "哪一个")
        put("what", "/wɒt/", "什么")
        put("who", "/huː/", "谁")
        put("when", "/wen/", "什么时候")
        put("where", "/weər/", "哪里")
        put("why", "/waɪ/", "为什么")
        put("how", "/haʊ/", "如何")
        put("all", "/ɔːl/", "全部")
        put("some", "/sʌm/", "一些")
        put("any", "/ˈeni/", "任何")
        put("more", "/mɔːr/", "更多的")
        put("most", "/məʊst/", "最；大部分")
        put("less", "/les/", "更少的")
        put("only", "/ˈəʊnli/", "仅仅；只")
        put("even", "/ˈiːvn/", "甚至")
        put("still", "/stɪl/", "仍然")
        put("also", "/ˈɔːlsəʊ/", "也")
        put("just", "/dʒʌst/", "刚刚；仅仅")
        put("very", "/ˈveri/", "非常")
        put("really", "/ˈrɪəli/", "真的")
        put("almost", "/ˈɔːlməʊst/", "几乎")
        put("always", "/ˈɔːlweɪz/", "总是")
        put("never", "/ˈnevər/", "从不")
        put("often", "/ˈɒfn/", "经常")
        put("sometimes", "/ˈsʌmtaɪmz/", "有时")
        put("again", "/əˈɡen/", "再次")
        put("already", "/ɔːlˈredi/", "已经")
        put("together", "/təˈɡeðər/", "一起")
        put("alone", "/əˈləʊn/", "独自")
        put("now", "/naʊ/", "现在")
        put("because", "/bɪˈkɒz/", "因为")
        put("two", "/tuː/", "二；两个")
        put("tub", "/tʌb/", "桶；盆")
        // 代词 / be 动词
        put("i", "/aɪ/", "我")
        put("me", "/miː/", "我（宾格）")
        put("my", "/maɪ/", "我的")
        put("we", "/wiː/", "我们")
        put("us", "/ʌs/", "我们（宾格）")
        put("our", "/ˈaʊər/", "我们的")
        put("you", "/juː/", "你；你们")
        put("your", "/jɔːr/", "你的")
        put("he", "/hiː/", "他")
        put("him", "/hɪm/", "他（宾格）")
        put("his", "/hɪz/", "他的")
        put("she", "/ʃiː/", "她")
        put("her", "/hɜːr/", "她；她的")
        put("it", "/ɪt/", "它")
        put("its", "/ɪts/", "它的")
        put("they", "/ðeɪ/", "他们")
        put("them", "/ðem/", "他们（宾格）")
        put("their", "/ðeər/", "他们的")
        put("be", "/biː/", "是；存在")
        put("am", "/æm/", "是（第一人称）")
        put("is", "/ɪz/", "是（第三人称）")
        put("are", "/ɑːr/", "是（复数）")
        put("was", "/wɒz/", "是（过去式）")
        put("were", "/wɜːr/", "是（过去式复数）")
        put("been", "/biːn/", "曾经；已存在")
        put("have", "/hæv/", "有；拥有")
        put("has", "/hæz/", "有（第三人称）")
        put("had", "/hæd/", "有（过去式）")
        put("do", "/duː/", "做；干")
        put("does", "/dʌz/", "做（第三人称）")
        put("did", "/dɪd/", "做（过去式）")
        put("will", "/wɪl/", "将要；会")
        put("would", "/wʊd/", "将会；愿意")
        put("can", "/kæn/", "能够")
        put("could", "/kʊd/", "能够；可以")
        put("should", "/ʃʊd/", "应该")
        put("must", "/mʌst/", "必须")
        // 高频动词
        put("go", "/ɡəʊ/", "去")
        put("went", "/went/", "去（过去式）")
        put("gone", "/ɡɒn/", "已去")
        put("come", "/kʌm/", "来")
        put("came", "/keɪm/", "来（过去式）")
        put("get", "/ɡet/", "得到；变得")
        put("got", "/ɡɒt/", "得到（过去式）")
        put("make", "/meɪk/", "制作；使")
        put("made", "/meɪd/", "做（过去式）")
        put("take", "/teɪk/", "拿；取")
        put("took", "/tʊk/", "拿（过去式）")
        put("give", "/ɡɪv/", "给")
        put("gave", "/ɡeɪv/", "给（过去式）")
        put("say", "/seɪ/", "说")
        put("said", "/sed/", "说（过去式）")
        put("see", "/siː/", "看见")
        put("saw", "/sɔː/", "看见（过去式）")
        put("seen", "/siːn/", "看见过")
        put("look", "/lʊk/", "看")
        put("find", "/faɪnd/", "找到")
        put("found", "/faʊnd/", "找到（过去式）")
        put("know", "/nəʊ/", "知道")
        put("knew", "/njuː/", "知道（过去式）")
        put("think", "/θɪŋk/", "认为；思考")
        put("thought", "/θɔːt/", "想法；认为（过去式）")
        put("want", "/wɒnt/", "想要")
        put("need", "/niːd/", "需要")
        put("like", "/laɪk/", "喜欢；像")
        put("love", "/lʌv/", "爱")
        put("feel", "/fiːl/", "感觉")
        put("felt", "/felt/", "感觉（过去式）")
        put("leave", "/liːv/", "离开；留下")
        put("left", "/left/", "离开（过去式）；左边")
        put("keep", "/kiːp/", "保持")
        put("kept", "/kept/", "保持（过去式）")
        put("buy", "/baɪ/", "买")
        put("bought", "/bɔːt/", "买（过去式）")
        put("bring", "/brɪŋ/", "带来")
        put("brought", "/brɔːt/", "带来（过去式）")
        put("tell", "/tel/", "告诉")
        put("told", "/təʊld/", "告诉（过去式）")
        put("ask", "/ɑːsk/", "问")
        put("asked", "/ɑːskt/", "问（过去式）")
        put("talk", "/tɔːk/", "交谈")
        put("talked", "/tɔːkt/", "交谈（过去式）")
        put("walk", "/wɔːk/", "走路")
        put("walked", "/wɔːkt/", "走路（过去式）")
        put("run", "/rʌn/", "跑")
        put("sit", "/sɪt/", "坐")
        put("stand", "/stænd/", "站")
        put("sleep", "/sliːp/", "睡觉")
        put("eat", "/iːt/", "吃")
        put("drink", "/drɪŋk/", "喝；饮料")
        put("work", "/wɜːk/", "工作；起作用")
        put("worked", "/wɜːkt/", "工作过")
        put("play", "/pleɪ/", "玩；播放")
        put("played", "/pleɪd/", "玩过；播放过")
        put("watch", "/wɒtʃ/", "观看")
        put("listen", "/ˈlɪsn/", "听")
        put("speak", "/spiːk/", "说（语言）")
        put("read", "/riːd/", "读")
        put("write", "/raɪt/", "写")
        put("learn", "/lɜːn/", "学习")
        put("study", "/ˈstʌdi/", "学习；研究")
        put("understand", "/ˌʌndərˈstænd/", "理解")
        put("remember", "/rɪˈmembər/", "记得")
        put("forget", "/fərˈɡet/", "忘记")
        put("open", "/ˈəʊpən/", "打开")
        put("opened", "/ˈəʊpənd/", "打开（过去式）")
        put("close", "/kləʊz/", "关闭")
        put("closed", "/kləʊzd/", "关闭（过去式）")
        put("start", "/stɑːt/", "开始")
        put("started", "/ˈstɑːtɪd/", "开始（过去式）")
        put("stop", "/stɒp/", "停止")
        put("stopped", "/stɒpt/", "停止（过去式）")
        put("finish", "/ˈfɪnɪʃ/", "完成")
        put("begin", "/bɪˈɡɪn/", "开始")
        put("end", "/end/", "结束")
        put("wait", "/weɪt/", "等待")
        put("help", "/help/", "帮助")
        put("helped", "/helpt/", "帮助过")
        put("turn", "/tɜːn/", "转动；变成")
        put("turned", "/tɜːnd/", "转动；变成（过去式）")
        put("call", "/kɔːl/", "叫做；打电话")
        put("called", "/kɔːld/", "叫做；打电话（过去式）")
        put("try", "/traɪ/", "尝试")
        put("tried", "/traɪd/", "尝试过")
        put("use", "/juːz/", "使用")
        put("used", "/juːzd/", "使用（过去式）")
        put("hope", "/həʊp/", "希望")
        put("believe", "/bɪˈliːv/", "相信")
        put("change", "/tʃeɪndʒ/", "改变")
        put("follow", "/ˈfɒləʊ/", "跟随")
        put("show", "/ʃəʊ/", "展示")
        put("showed", "/ʃəʊd/", "展示过")
        put("hear", "/hɪər/", "听见")
        put("heard", "/hɜːd/", "听见（过去式）")
        // 名词 / 形容词 / 副词
        put("people", "/ˈpiːpl/", "人们")
        put("person", "/ˈpɜːsn/", "人")
        put("family", "/ˈfæməli/", "家庭")
        put("friend", "/frend/", "朋友")
        put("child", "/tʃaɪld/", "孩子")
        put("children", "/ˈtʃɪldrən/", "孩子们")
        put("man", "/mæn/", "男人")
        put("men", "/men/", "男人们")
        put("woman", "/ˈwʊmən/", "女人")
        put("women", "/ˈwɪmɪn/", "女人们")
        put("boy", "/bɔɪ/", "男孩")
        put("girl", "/ɡɜːl/", "女孩")
        put("life", "/laɪf/", "生活；生命")
        put("world", "/wɜːld/", "世界")
        put("home", "/həʊm/", "家")
        put("house", "/haʊs/", "房子")
        put("room", "/ruːm/", "房间")
        put("door", "/dɔːr/", "门")
        put("window", "/ˈwɪndəʊ/", "窗户")
        put("table", "/ˈteɪbl/", "桌子")
        put("chair", "/tʃeər/", "椅子")
        put("time", "/taɪm/", "时间")
        put("year", "/jɪər/", "年")
        put("day", "/deɪ/", "天；日子")
        put("hour", "/ˈaʊər/", "小时")
        put("minute", "/ˈmɪnɪt/", "分钟")
        put("second", "/ˈsekənd/", "秒；第二")
        put("morning", "/ˈmɔːnɪŋ/", "早晨")
        put("evening", "/ˈiːvnɪŋ/", "傍晚")
        put("night", "/naɪt/", "夜晚")
        put("season", "/ˈsiːzn/", "季节")
        put("spring", "/sprɪŋ/", "春天")
        put("summer", "/ˈsʌmər/", "夏天")
        put("autumn", "/ˈɔːtəm/", "秋天")
        put("winter", "/ˈwɪntər/", "冬天")
        put("word", "/wɜːd/", "单词")
        put("sentence", "/ˈsentəns/", "句子")
        put("language", "/ˈlæŋɡwɪdʒ/", "语言")
        put("english", "/ˈɪŋɡlɪʃ/", "英语")
        put("story", "/ˈstɔːri/", "故事")
        put("book", "/bʊk/", "书")
        put("movie", "/ˈmuːvi/", "电影")
        put("video", "/ˈvɪdiəʊ/", "视频")
        put("music", "/ˈmjuːzɪk/", "音乐")
        put("sound", "/saʊnd/", "声音")
        put("voice", "/vɔɪs/", "嗓音")
        put("question", "/ˈkwestʃən/", "问题")
        put("answer", "/ˈɑːnsər/", "回答；答案")
        put("teacher", "/ˈtiːtʃər/", "老师")
        put("student", "/ˈstjuːdnt/", "学生")
        put("good", "/ɡʊd/", "好的")
        put("great", "/ɡreɪt/", "很棒的；伟大的")
        put("best", "/best/", "最好的")
        put("better", "/ˈbetər/", "更好的")
        put("new", "/njuː/", "新的")
        put("old", "/əʊld/", "老的；旧的")
        put("young", "/jʌŋ/", "年轻的")
        put("big", "/bɪɡ/", "大的")
        put("small", "/smɔːl/", "小的")
        put("long", "/lɒŋ/", "长的")
        put("short", "/ʃɔːt/", "短的")
        put("high", "/haɪ/", "高的")
        put("low", "/ləʊ/", "低的")
        put("easy", "/ˈiːzi/", "容易的")
        put("difficult", "/ˈdɪfɪkəlt/", "困难的")
        put("important", "/ɪmˈpɔːtnt/", "重要的")
        put("different", "/ˈdɪfrənt/", "不同的")
        put("same", "/seɪm/", "相同的")
        put("beautiful", "/ˈbjuːtɪfl/", "美丽的")
        put("quiet", "/ˈkwaɪət/", "安静的")
        put("slow", "/sləʊ/", "缓慢的")
        put("slowly", "/ˈsləʊli/", "缓慢地")
        put("familiar", "/fəˈmɪliər/", "熟悉的")
        put("unfamiliar", "/ˌʌnfəˈmɪliər/", "不熟悉的")
        put("distant", "/ˈdɪstənt/", "遥远的")
        put("distance", "/ˈdɪstəns/", "距离")
        // 自然 / 画面常见词（含历史验收片源里的词形）
        put("flower", "/ˈflaʊər/", "花")
        put("flowers", "/ˈflaʊərz/", "花（复数）")
        put("wildflower", "/ˈwaɪldflaʊər/", "野花")
        put("wildflowers", "/ˈwaɪldflaʊərz/", "野花（复数）")
        put("garden", "/ˈɡɑːdn/", "花园")
        put("plant", "/plɑːnt/", "植物；种植")
        put("plants", "/plɑːnts/", "植物（复数）")
        put("tree", "/triː/", "树")
        put("trees", "/triːz/", "树（复数）")
        put("leaf", "/liːf/", "叶子")
        put("leaves", "/liːvz/", "叶子（复数）")
        put("grass", "/ɡrɑːs/", "草")
        put("path", "/pɑːθ/", "小路")
        put("pathway", "/ˈpɑːθweɪ/", "小径")
        put("farm", "/fɑːm/", "农场")
        put("farmer", "/ˈfɑːmər/", "农民")
        put("farmers", "/ˈfɑːmərz/", "农民（复数）")
        put("crop", "/krɒp/", "农作物")
        put("crops", "/krɒps/", "农作物（复数）")
        put("soil", "/sɔɪl/", "土壤")
        put("earth", "/ɜːθ/", "土地；地球")
        put("water", "/ˈwɔːtər/", "水")
        put("sun", "/sʌn/", "太阳")
        put("sky", "/skaɪ/", "天空")
        put("cloud", "/klaʊd/", "云")
        put("rain", "/reɪn/", "雨")
        put("wind", "/wɪnd/", "风")
        put("seed", "/siːd/", "种子")
        put("grow", "/ɡrəʊ/", "生长；种植")
        put("grows", "/ɡrəʊz/", "生长（第三人称）")
        put("growing", "/ˈɡrəʊɪŋ/", "生长中")
        put("bloom", "/bluːm/", "开花")
        // 历史验收片源里的动词词形
        put("observe", "/əbˈzɜːv/", "观察")
        put("observed", "/əbˈzɜːvd/", "观察到")
        put("preserve", "/prɪˈzɜːv/", "保护；保存")
        put("preserved", "/prɪˈzɜːvd/", "被保存的")
        put("debate", "/dɪˈbeɪt/", "辩论")
        put("debated", "/dɪˈbeɪtɪd/", "辩论过")
        put("reluctant", "/rɪˈlʌktənt/", "不情愿的")
        put("reluctantly", "/rɪˈlʌktəntli/", "不情愿地")
        put("abandon", "/əˈbændən/", "放弃")
        put("abandoned", "/əˈbændənd/", "被遗弃的")
        put("mystery", "/ˈmɪstəri/", "神秘；谜")
        put("mysterious", "/mɪˈstɪəriəs/", "神秘的")
        put("memorize", "/ˈmeməraɪz/", "记住")
        put("memorized", "/ˈmeməraɪzd/", "记住了")
        put("flourish", "/ˈflʌrɪʃ/", "繁荣")
        put("flourished", "/ˈflʌrɪʃt/", "繁荣了")
        put("neglect", "/nɪˈɡlekt/", "忽视")
        put("neglected", "/nɪˈɡlektɪd/", "被忽视的")
        put("examine", "/ɪɡˈzæmɪn/", "检查")
        put("examined", "/ɪɡˈzæmɪnd/", "检查过")
        put("cultivate", "/ˈkʌltɪveɪt/", "培育")
        put("cultivated", "/ˈkʌltɪveɪtɪd/", "被培育的")
    }

    fun dictionarySize(): Int = LOCAL_DICTIONARY.size
}
