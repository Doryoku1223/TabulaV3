package com.liangqing.photos.vision

/**
 * r558：中文搜索词 → ML Kit 英文标签的映射表。
 *
 * 为什么需要它：ML Kit 默认图像标签模型**只返回英文标签**（400+ 类固定集合，`ImageLabel.index`
 * 需要自建本地化表），而用户一定用中文搜「河流」。这里不做翻译，做的是**候选词展开**：
 * 中文词 → 若干英文标签词，逐个到标签库里 LIKE 匹配，任一命中就算这张照片命中。
 *
 * 三条设计取舍：
 * - 只收日常高频词，不收生僻词：400 类模型本来就认不出「喷泉」「走廊」，映射了也白映射。
 * - 允许一个中文词对应多个英文标签（「海」→ sea / ocean / beach / coast），提高召回。
 * - 英文照原样直接查（用户搜 `river` 也能命中），不做二次处理。
 */
object VisionQueryMap {

    private val MAP: Map<String, List<String>> = mapOf(
        // 自然与风景
        "河" to listOf("river", "stream", "water"),
        "河流" to listOf("river", "stream", "water"),
        "湖" to listOf("lake", "water"),
        "海" to listOf("sea", "ocean", "beach", "coast", "water"),
        "海边" to listOf("beach", "sea", "ocean", "coast"),
        "沙滩" to listOf("beach", "sand", "sea"),
        "瀑布" to listOf("waterfall", "water"),
        "水" to listOf("water", "river", "lake", "sea"),
        "山" to listOf("mountain", "hill", "landscape"),
        "雪" to listOf("snow", "winter"),
        "天空" to listOf("sky", "cloud"),
        "云" to listOf("cloud", "sky"),
        "树" to listOf("tree", "forest", "plant"),
        "森林" to listOf("forest", "tree", "woods"),
        "花" to listOf("flower", "plant", "garden"),
        "草地" to listOf("grass", "field", "park", "meadow"),
        "日落" to listOf("sunset", "sunrise", "sky", "dusk"),
        "日出" to listOf("sunrise", "sunset", "sky"),
        "风景" to listOf("landscape", "scenery", "nature", "mountain", "sky"),
        "夜景" to listOf("night", "city", "skyline", "light"),
        // 动物
        "猫" to listOf("cat", "kitten"),
        "狗" to listOf("dog", "puppy"),
        "鸟" to listOf("bird"),
        "鱼" to listOf("fish"),
        "动物" to listOf("animal", "wildlife", "pet"),
        "宠物" to listOf("pet", "dog", "cat", "animal"),
        // 食物
        "美食" to listOf("food", "dish", "cuisine", "meal"),
        "食物" to listOf("food", "dish", "meal"),
        "菜" to listOf("dish", "food", "cuisine"),
        "水果" to listOf("fruit", "food"),
        "咖啡" to listOf("coffee", "drink", "cup"),
        "蛋糕" to listOf("cake", "dessert", "food"),
        "饮料" to listOf("drink", "beverage", "coffee", "cup"),
        // 交通
        "车" to listOf("car", "vehicle", "automobile"),
        "汽车" to listOf("car", "vehicle", "automobile"),
        "公交" to listOf("bus", "vehicle"),
        "火车" to listOf("train", "railway", "vehicle"),
        "自行车" to listOf("bicycle", "bike", "vehicle"),
        "船" to listOf("boat", "ship", "water"),
        "飞机" to listOf("airplane", "aircraft", "sky"),
        "路" to listOf("road", "street"),
        "街" to listOf("street", "road", "city"),
        // 建筑与场景
        "建筑" to listOf("building", "architecture", "house"),
        "房子" to listOf("house", "building", "home"),
        "城市" to listOf("city", "urban", "building", "skyscraper"),
        "桥" to listOf("bridge", "architecture"),
        "室内" to listOf("room", "interior", "indoor", "furniture"),
        // 人物与活动
        "人" to listOf("person", "people", "portrait"),
        "自拍" to listOf("selfie", "portrait", "face", "person"),
        "小孩" to listOf("child", "baby", "kid", "person"),
        "婚礼" to listOf("wedding", "bride", "ceremony", "person"),
        "聚会" to listOf("party", "celebration", "crowd", "people"),
        "运动" to listOf("sport", "sports", "game", "athlete"),
        "演唱会" to listOf("concert", "music", "stage", "crowd"),
        "烟花" to listOf("fireworks", "night", "celebration"),
        // 物品
        "手机" to listOf("phone", "mobile phone", "smartphone"),
        "电脑" to listOf("laptop", "computer", "screen"),
        "书" to listOf("book", "paper"),
        "文件" to listOf("document", "paper", "text"),
        "牌子" to listOf("sign", "poster", "text"),
        "屏幕" to listOf("screen", "monitor", "display", "television")
    )

    /**
     * 查询词 → 英文候选标签。中文词查表，英文/数字原样带上（去重、全小写）。
     *
     * 查不到映射的中文词只返回它自己 —— 会让标签库 LIKE 落空，这是诚实行为：
     * 与其猜一个不相干的英文词、给用户一堆错结果，不如什么都不给。
     */
    fun expand(query: String): List<String> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return (listOf(q) + MAP[q].orEmpty()).distinct()
    }

    /** 这个词有没有中文映射（UI 用来解释「为什么搜不到」）。 */
    fun knows(query: String): Boolean = MAP.containsKey(query.trim().lowercase())
}
