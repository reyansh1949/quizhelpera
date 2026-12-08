package com.example.quizhelper

class Opt(val letter: String, val text: String, val cx: Int, val cy: Int)

object Logic {

    fun norm(s: String): String {
        return s.lowercase().replace("\r", "").trim().replace(Regex("\\s+"), " ")
    }

    // answers.txt jaisa: "sawal | jawab" (ek line mein ek)
    fun parseAnswers(raw: String): Map<String, String> {
        val m = HashMap<String, String>()
        for (line in raw.split("\n")) {
            val i = line.indexOf('|')
            if (i <= 0) continue
            val q = norm(line.substring(0, i))
            val a = norm(line.substring(i + 1))
            if (q.isNotEmpty() && a.isNotEmpty() && !m.containsKey(q)) m[q] = a
        }
        return m
    }

    // Math ka sawal ho to jawab (text) deta hai, warna null
    fun calc(question: String): String? {
        var e = question.trim()
        if (e.lowercase().startsWith("what is ")) e = e.substring(8)
        val cut = e.indexOfFirst { it == '?' || it == '=' }
        if (cut >= 0) e = e.substring(0, cut)
        e = e.replace('×', '*').replace('÷', '/').replace('x', '*').replace('X', '*')
        if (e.isBlank()) return null
        if (!Regex("^[0-9+*/(). -]+$").matches(e)) return null
        val v = Expr(e).parse() ?: return null
        return v.toString()
    }

    // Jawab ke hisaab se option chuno
    fun pick(ans: String, opts: List<Opt>): Opt? {
        val a = norm(ans)
        if (Regex("^[a-d]$").matches(a)) {
            for (o in opts) if (o.letter.lowercase() == a) return o
            return null
        }
        val an = a.toDoubleOrNull()
        for (o in opts) {
            val t = norm(o.text)
            val tn = t.toDoubleOrNull()
            if (an != null && tn != null) {
                if (Math.abs(an - tn) < 0.01) return o
            } else if (a == t) {
                return o
            }
        }
        return null
    }
}

class Expr(private val s: String) {
    private var i = 0

    fun parse(): Double? {
        return try {
            val v = expr()
            skip()
            if (i != s.length) null else v
        } catch (e: Exception) {
            null
        }
    }

    private fun skip() {
        while (i < s.length && s[i] == ' ') i++
    }

    private fun expr(): Double {
        var v = term()
        while (true) {
            skip()
            if (i < s.length && s[i] == '+') { i++; v += term() }
            else if (i < s.length && s[i] == '-') { i++; v -= term() }
            else break
        }
        return v
    }

    private fun term(): Double {
        var v = factor()
        while (true) {
            skip()
            if (i < s.length && s[i] == '*') { i++; v *= factor() }
            else if (i < s.length && s[i] == '/') { i++; v /= factor() }
            else break
        }
        return v
    }

    private fun factor(): Double {
        skip()
        if (i < s.length && s[i] == '-') { i++; return -factor() }
        if (i < s.length && s[i] == '(') {
            i++
            val v = expr()
            skip()
            if (i >= s.length || s[i] != ')') throw IllegalStateException("bracket")
            i++
            return v
        }
        val st = i
        while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
        if (st == i) throw IllegalStateException("number")
        return s.substring(st, i).toDouble()
    }
}
