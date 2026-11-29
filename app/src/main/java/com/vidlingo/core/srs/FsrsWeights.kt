package com.vidlingo.core.srs

/**
 * FSRS-4.5 的 17 个权重 w0..w16。
 *
 * 来源（fsrs4anki / ts-fsrs 官方默认值）：
 * https://github.com/open-spaced-repetition/ts-fsrs/blob/main/packages/fsrs/src/models/fsrs-4dot5/constants.ts
 *   FSRS4Dot5_DEFAULT_WEIGHTS = [0.4872, 1.4003, 3.7145, 13.8206, 5.1618,
 *                                1.2298, 0.8975, 0.031,  1.6474, 0.1367,
 *                                1.0461, 2.1072, 0.0793, 0.3246, 1.587,
 *                                0.2272, 2.8755]  (w0..w16, 共 17 个)
 * 对应 fsrs-benchmark 的 models/fsrs_v4dot5.py。
 *
 * 权重索引语义（与 fsrs4anki 一致）：
 *   w[0..3]  Again/Hard/Good/Easy 的初始稳定度 S₀(G)
 *   w[4]     难度基线（Good 的初始难度，也是均值回归锚点）
 *   w[5]     评分对难度的敏感度（D₀(G) = w4 - (G-3)*w5）
 *   w[6]     每次评分的难度调整步长
 *   w[7]     难度向 w4 均值回归的比重
 *   w[8]     成功回忆时稳定度增长基数 e^w8
 *   w[9]     稳定度衰减指数 S^(-w9)
 *   w[10]    记忆保持率敏感度 e^((1-R)*w10)
 *   w[11]    遗忘后稳定度缩放
 *   w[12]    遗忘后难度指数 D^(-w12)
 *   w[13]    遗忘后稳定度偏移 (S+1)^w13 - 1
 *   w[14]    遗忘后保持率衰减 e^((1-R)*w14)
 *   w[15]    Hard 惩罚系数
 *   w[16]    Easy 奖励系数
 *
 * 重训预留：权重通过 [Fsrs] 构造器注入。未来用真实复习数据训练出新的 17 维
 * 向量后，只需调用 [FsrsWeights.trained] 构造实例并替换注入，算法代码不变。
 */
class FsrsWeights private constructor(val w: DoubleArray) {

    init {
        require(w.size == 17) { "FSRS-4.5 需要恰好 17 个权重，实际 ${w.size}" }
    }

    val sMin: Double = 0.01
    val sMax: Double = 36_500.0
    val dMin: Double = 1.0
    val dMax: Double = 10.0

    companion object {
        /** 官方默认权重，来自 fsrs4anki / ts-fsrs FSRS-4.5。 */
        val DEFAULT = FsrsWeights(
            doubleArrayOf(
                0.4872, 1.4003, 3.7145, 13.8206, 5.1618,
                1.2298, 0.8975, 0.031, 1.6474, 0.1367,
                1.0461, 2.1072, 0.0793, 0.3246, 1.587,
                0.2272, 2.8755,
            ),
        )

        /**
         * 用真实复习数据重训后替换权重的唯一入口。
         * 训练流程不在本模块（VidLingo 本地优先，不上传复习日志）；
         * 此函数仅预留结构，保证未来换权重不改算法与调度代码。
         */
        fun trained(values: DoubleArray): FsrsWeights = FsrsWeights(values.copyOf())
    }
}
