package ntu.ntth.grandsoniq.core.common

import kotlin.math.abs

internal data class QrMatrix(
    val size: Int,
    private val modules: BooleanArray
) {
    operator fun get(row: Int, col: Int): Boolean = modules[row * size + col]
}

internal object GrandSoniqQrCode {

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val ecPerBlock: Int,
        val group1Blocks: Int,
        val group1DataCodewords: Int,
        val group2Blocks: Int = 0,
        val group2DataCodewords: Int = 0,
        val alignmentCoords: IntArray = intArrayOf()
    ) {
        val totalDataCodewords: Int
            get() = group1Blocks * group1DataCodewords + group2Blocks * group2DataCodewords

        val charCountBits: Int
            get() = if (version <= 9) 8 else 16

        val maxByteCapacity: Int
            get() = (totalDataCodewords * 8 - 4 - charCountBits) / 8
    }

    // Bảng thông số chuẩn ISO/IEC 18004 cho Error Correction Level M (15% phục hồi lỗi)
    private val VERSION_SPECS_M = listOf(
        VersionSpec(1, 26, 10, 1, 16, alignmentCoords = intArrayOf()),
        VersionSpec(2, 44, 16, 1, 28, alignmentCoords = intArrayOf(6, 18)),
        VersionSpec(3, 70, 26, 1, 44, alignmentCoords = intArrayOf(6, 22)),
        VersionSpec(4, 100, 18, 2, 32, alignmentCoords = intArrayOf(6, 26)),
        VersionSpec(5, 134, 24, 2, 43, alignmentCoords = intArrayOf(6, 30)),
        VersionSpec(6, 172, 16, 4, 27, alignmentCoords = intArrayOf(6, 34)),
        VersionSpec(7, 196, 18, 4, 31, alignmentCoords = intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 22, 2, 38, 2, 39, alignmentCoords = intArrayOf(6, 24, 42)),
        VersionSpec(9, 292, 22, 3, 36, 2, 37, alignmentCoords = intArrayOf(6, 26, 46)),
        VersionSpec(10, 346, 26, 4, 43, 1, 44, alignmentCoords = intArrayOf(6, 28, 50))
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) {
                x = x xor 0x11D
            }
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    fun encode(text: String): QrMatrix {
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        val spec = VERSION_SPECS_M.firstOrNull { rawBytes.size <= it.maxByteCapacity }
            ?: VERSION_SPECS_M.last()
        val payloadBytes = if (rawBytes.size <= spec.maxByteCapacity) {
            rawBytes
        } else {
            rawBytes.copyOf(spec.maxByteCapacity)
        }

        val dataCodewords = encodeDataCodewords(payloadBytes, spec)
        val finalStream = buildInterleavedStream(dataCodewords, spec)
        val bitStream = toBitArray(finalStream)

        val size = spec.version * 4 + 17
        val baseModules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        drawFunctionPatterns(size, spec, baseModules, isFunction)
        placeDataBits(size, baseModules, isFunction, bitStream)

        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestModules = baseModules

        for (mask in 0 until 8) {
            val candidate = baseModules.copyOf()
            applyDataMask(size, candidate, isFunction, mask)
            drawFormatInformation(size, ecBits = 0b00, mask = mask, modules = candidate)
            if (spec.version >= 7) {
                drawVersionInformation(size, spec.version, candidate)
            }
            val penalty = computePenaltyScore(size, candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestModules = candidate
            }
        }

        // Đảm bảo thông tin định dạng được áp dụng cho mask tốt nhất
        if (bestMask == 0 && bestPenalty == Int.MAX_VALUE) {
            drawFormatInformation(size, ecBits = 0b00, mask = 0, modules = bestModules)
        }

        return QrMatrix(size = size, modules = bestModules)
    }

    private fun encodeDataCodewords(payload: ByteArray, spec: VersionSpec): IntArray {
        val bits = ArrayList<Boolean>(spec.totalDataCodewords * 8)

        fun appendBits(value: Int, bitCount: Int) {
            for (i in bitCount - 1 downTo 0) {
                bits.add(((value ushr i) and 1) != 0)
            }
        }

        // Mode indicator: Byte mode (0100)
        appendBits(0b0100, 4)
        appendBits(payload.size, spec.charCountBits)
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        val capacityBits = spec.totalDataCodewords * 8
        val terminatorBits = minOf(4, capacityBits - bits.size)
        repeat(terminatorBits) { bits.add(false) }

        while (bits.size % 8 != 0 && bits.size < capacityBits) {
            bits.add(false)
        }

        val codewords = IntArray(spec.totalDataCodewords)
        val byteCount = bits.size / 8
        for (i in 0 until byteCount) {
            var value = 0
            for (b in 0 until 8) {
                value = (value shl 1) or if (bits[i * 8 + b]) 1 else 0
            }
            codewords[i] = value
        }

        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        for (i in byteCount until spec.totalDataCodewords) {
            codewords[i] = padBytes[padIdx % 2]
            padIdx++
        }
        return codewords
    }

    private fun buildInterleavedStream(data: IntArray, spec: VersionSpec): IntArray {
        val dataBlocks = ArrayList<IntArray>(spec.group1Blocks + spec.group2Blocks)
        val ecBlocks = ArrayList<IntArray>(spec.group1Blocks + spec.group2Blocks)
        val generator = rsGeneratorPoly(spec.ecPerBlock)

        var offset = 0
        repeat(spec.group1Blocks) {
            val block = data.copyOfRange(offset, offset + spec.group1DataCodewords)
            offset += spec.group1DataCodewords
            dataBlocks.add(block)
            ecBlocks.add(rsComputeRemainder(block, generator, spec.ecPerBlock))
        }
        repeat(spec.group2Blocks) {
            val block = data.copyOfRange(offset, offset + spec.group2DataCodewords)
            offset += spec.group2DataCodewords
            dataBlocks.add(block)
            ecBlocks.add(rsComputeRemainder(block, generator, spec.ecPerBlock))
        }

        val result = IntArray(spec.totalCodewords)
        var outIdx = 0
        val maxDataLen = maxOf(spec.group1DataCodewords, spec.group2DataCodewords)
        for (i in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (i < block.size) {
                    result[outIdx++] = block[i]
                }
            }
        }
        for (i in 0 until spec.ecPerBlock) {
            for (ec in ecBlocks) {
                result[outIdx++] = ec[i]
            }
        }
        return result
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = IntArray(degree + 1)
        poly[0] = 1
        var currentLen = 1
        for (i in 0 until degree) {
            val next = IntArray(degree + 1)
            val root = GF_EXP[i]
            for (j in 0 until currentLen) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
            currentLen++
        }
        return poly
    }

    private fun rsComputeRemainder(data: IntArray, generator: IntArray, ecLen: Int): IntArray {
        val buffer = IntArray(data.size + ecLen)
        data.copyInto(buffer)
        for (i in data.indices) {
            val coef = buffer[i]
            if (coef != 0) {
                for (j in 0 until ecLen + 1) {
                    buffer[i + j] = buffer[i + j] xor gfMul(generator[j], coef)
                }
            }
        }
        return buffer.copyOfRange(data.size, data.size + ecLen)
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun toBitArray(codewords: IntArray): BooleanArray {
        val bits = BooleanArray(codewords.size * 8)
        for (i in codewords.indices) {
            val cw = codewords[i]
            for (b in 0 until 8) {
                bits[i * 8 + b] = ((cw ushr (7 - b)) and 1) != 0
            }
        }
        return bits
    }

    private fun drawFunctionPatterns(
        size: Int,
        spec: VersionSpec,
        modules: BooleanArray,
        isFunction: BooleanArray
    ) {
        fun setModule(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                val idx = r * size + c
                modules[idx] = dark
                isFunction[idx] = true
            }
        }

        fun drawFinderWithSeparator(topRow: Int, leftCol: Int) {
            for (dy in -1..7) {
                for (dx in -1..7) {
                    val dark = dy in 0..6 && dx in 0..6 && (
                        dy == 0 || dy == 6 || dx == 0 || dx == 6 ||
                            (dy in 2..4 && dx in 2..4)
                        )
                    setModule(topRow + dy, leftCol + dx, dark)
                }
            }
        }

        drawFinderWithSeparator(0, 0)
        drawFinderWithSeparator(0, size - 7)
        drawFinderWithSeparator(size - 7, 0)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = i % 2 == 0
            setModule(6, i, dark)
            setModule(i, 6, dark)
        }

        // Alignment patterns
        val coords = spec.alignmentCoords
        for (cy in coords) {
            for (cx in coords) {
                val overlapsTopLeft = cy <= 8 && cx <= 8
                val overlapsTopRight = cy <= 8 && cx >= size - 9
                val overlapsBottomLeft = cy >= size - 9 && cx <= 8
                if (overlapsTopLeft || overlapsTopRight || overlapsBottomLeft) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dark = maxOf(abs(dy), abs(dx)) != 1
                        setModule(cy + dy, cx + dx, dark)
                    }
                }
            }
        }

        // Dark module
        setModule(size - 8, 8, true)

        // Reserve format information zones
        for (i in 0..8) {
            if (!isFunction[8 * size + i]) isFunction[8 * size + i] = true
            if (!isFunction[i * size + 8]) isFunction[i * size + 8] = true
        }
        for (i in size - 8 until size) {
            isFunction[8 * size + i] = true
            if (i >= size - 7) {
                isFunction[i * size + 8] = true
            }
        }

        // Reserve version information zones (V >= 7)
        if (spec.version >= 7) {
            for (i in 0 until 6) {
                for (j in 0 until 3) {
                    isFunction[i * size + (size - 11 + j)] = true
                    isFunction[(size - 11 + j) * size + i] = true
                }
            }
        }
    }

    private fun placeDataBits(
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray,
        bitStream: BooleanArray
    ) {
        var bitIdx = 0
        var col = size - 1
        var goingUp = true

        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until size) {
                val row = if (goingUp) size - 1 - step else step
                for (dc in 0..1) {
                    val c = col - dc
                    val idx = row * size + c
                    if (!isFunction[idx]) {
                        modules[idx] = if (bitIdx < bitStream.size) bitStream[bitIdx++] else false
                    }
                }
            }
            col -= 2
            goingUp = !goingUp
        }
    }

    private fun applyDataMask(
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray,
        mask: Int
    ) {
        for (r in 0 until size) {
            for (c in 0 until size) {
                val idx = r * size + c
                if (!isFunction[idx] && isMaskCondition(mask, r, c)) {
                    modules[idx] = !modules[idx]
                }
            }
        }
    }

    private fun isMaskCondition(mask: Int, r: Int, c: Int): Boolean = when (mask) {
        0 -> (r + c) % 2 == 0
        1 -> r % 2 == 0
        2 -> c % 3 == 0
        3 -> (r + c) % 3 == 0
        4 -> (r / 2 + c / 3) % 2 == 0
        5 -> (r * c) % 2 + (r * c) % 3 == 0
        6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0
        7 -> ((r + c) % 2 + (r * c) % 3) % 2 == 0
        else -> false
    }

    private fun drawFormatInformation(
        size: Int,
        ecBits: Int,
        mask: Int,
        modules: BooleanArray
    ) {
        val data = (ecBits shl 3) or mask
        var rem = data shl 10
        for (i in 4 downTo 0) {
            if ((rem ushr (i + 10)) and 1 != 0) {
                rem = rem xor (0x537 shl i)
            }
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        fun bit(pos: Int): Boolean = ((bits ushr pos) and 1) != 0

        for (i in 0..5) {
            modules[8 * size + i] = bit(14 - i)
            modules[i * size + 8] = bit(i)
        }
        modules[8 * size + 7] = bit(8)
        modules[8 * size + 8] = bit(7)
        modules[7 * size + 8] = bit(6)

        for (i in 0 until 7) {
            modules[(size - 1 - i) * size + 8] = bit(14 - i)
        }
        for (i in 0 until 8) {
            modules[8 * size + (size - 8 + i)] = bit(7 - i)
        }
    }

    private fun drawVersionInformation(size: Int, version: Int, modules: BooleanArray) {
        var rem = version shl 12
        for (i in 5 downTo 0) {
            if ((rem ushr (i + 12)) and 1 != 0) {
                rem = rem xor (0x1F25 shl i)
            }
        }
        val bits = (version shl 12) or rem
        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) != 0
            val a = i / 3
            val b = i % 3
            modules[a * size + (size - 11 + b)] = dark
            modules[(size - 11 + b) * size + a] = dark
        }
    }

    private fun computePenaltyScore(size: Int, modules: BooleanArray): Int {
        var penalty = 0

        // Rule 1: runs of 5+ same color in rows and columns
        for (r in 0 until size) {
            var runColor = modules[r * size]
            var runLen = 1
            for (c in 1 until size) {
                val cur = modules[r * size + c]
                if (cur == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = cur
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        for (c in 0 until size) {
            var runColor = modules[c]
            var runLen = 1
            for (r in 1 until size) {
                val cur = modules[r * size + c]
                if (cur == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = cur
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }

        // Rule 2: 2x2 blocks of same color
        for (r in 0 until size - 1) {
            for (c in 0 until size - 1) {
                val color = modules[r * size + c]
                if (color == modules[r * size + c + 1] &&
                    color == modules[(r + 1) * size + c] &&
                    color == modules[(r + 1) * size + c + 1]
                ) {
                    penalty += 3
                }
            }
        }

        // Rule 3: finder-like patterns in rows and columns
        for (r in 0 until size) {
            for (c in 0..size - 11) {
                if (matchesFinderPatternRow(modules, size, r, c)) penalty += 40
            }
        }
        for (c in 0 until size) {
            for (r in 0..size - 11) {
                if (matchesFinderPatternCol(modules, size, r, c)) penalty += 40
            }
        }

        // Rule 4: dark module ratio balance
        var darkCount = 0
        for (m in modules) if (m) darkCount++
        val total = size * size
        val percent = (darkCount * 100) / total
        val k = abs(percent - 50) / 5
        penalty += k * 10

        return penalty
    }

    private fun matchesFinderPatternRow(m: BooleanArray, size: Int, r: Int, c: Int): Boolean {
        val base = r * size + c
        val p1 = m[base] && !m[base + 1] && m[base + 2] && m[base + 3] && m[base + 4] && !m[base + 5] && m[base + 6] &&
            !m[base + 7] && !m[base + 8] && !m[base + 9] && !m[base + 10]
        val p2 = !m[base] && !m[base + 1] && !m[base + 2] && !m[base + 3] &&
            m[base + 4] && !m[base + 5] && m[base + 6] && m[base + 7] && m[base + 8] && !m[base + 9] && m[base + 10]
        return p1 || p2
    }

    private fun matchesFinderPatternCol(m: BooleanArray, size: Int, r: Int, c: Int): Boolean {
        fun at(dr: Int) = m[(r + dr) * size + c]
        val p1 = at(0) && !at(1) && at(2) && at(3) && at(4) && !at(5) && at(6) &&
            !at(7) && !at(8) && !at(9) && !at(10)
        val p2 = !at(0) && !at(1) && !at(2) && !at(3) &&
            at(4) && !at(5) && at(6) && at(7) && at(8) && !at(9) && at(10)
        return p1 || p2
    }
}
