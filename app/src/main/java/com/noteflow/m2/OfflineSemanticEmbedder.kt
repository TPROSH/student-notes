package com.noteflow.m2

import java.util.Locale
import kotlin.math.sqrt

/**
 * v1.6.0 100% Offline Local Semantic Embedder (64-dim dense L2-normalized vectors).
 * Combines:
 * 1) 24 curated STEM / Electrical Engineering / Mathematics / Control / CS conceptual clusters
 *    so conceptually linked notes (e.g., "rotating magnetic field" <-> "synchronous speed" <-> "induction motor")
 *    achieve high cosine similarity even when they share zero literal words.
 * 2) 40 signed feature-hashed dimensions over stemmed tokens and character 3-grams for general-domain recall.
 * Zero network calls, zero external model download required, sub-millisecond per page.
 */
object OfflineSemanticEmbedder {

    private const val DIM = 64
    private const val CLUSTER_DIMS = 24
    private const val HASH_DIMS = DIM - CLUSTER_DIMS

    private val CONCEPT_CLUSTERS: List<Set<String>> = listOf(
        // 0: Induction & Synchronous Machines
        setOf("induction", "synchronous", "stator", "rotor", "slip", "rotating", "magnetic", "torque", "cage", "squirrel", "salient", "alternator", "armature"),
        // 1: Transformers & Magnetic Circuits
        setOf("transformer", "winding", "primary", "secondary", "flux", "core", "hysteresis", "eddy", "reluctance", "mmf", "emf", "turns", "ratio", "leakage"),
        // 2: DC Machines
        setOf("commutator", "brushes", "shunt", "series", "compound", "back", "interpoles", "lap", "wave", "dc", "motor", "generator"),
        // 3: Power Systems & Transmission
        setOf("transmission", "perunit", "bus", "admittance", "ybus", "zbus", "loadflow", "newton", "raphson", "fault", "symmetrical", "sequence", "corona", "ferranti", "swing", "stability"),
        // 4: Control Systems & Stability
        setOf("transfer", "laplace", "sdomain", "pole", "poles", "zero", "zeros", "routh", "hurwitz", "nyquist", "bode", "root", "locus", "gain", "phase", "margin", "pid", "feedback", "damping", "overshoot"),
        // 5: State-Space & Modern Control
        setOf("statespace", "controllability", "observability", "lyapunov", "lqr", "kalman", "mpc", "optimal", "matrix", "eigenvalue", "eigenvector", "jacobian", "linearization"),
        // 6: Circuit Analysis & Network Theorems
        setOf("kvl", "kcl", "kirchhoff", "mesh", "nodal", "thevenin", "norton", "superposition", "impedance", "phasor", "resonance", "transient", "rlc", "twoport", "abcd"),
        // 7: Signals & Systems / DSP
        setOf("fourier", "dft", "fft", "ztransform", "convolution", "sampling", "nyquist", "aliasing", "impulse", "lti", "spectrum", "filter", "lowpass", "highpass", "bandpass"),
        // 8: Analog Electronics & Op-Amps
        setOf("opamp", "bjt", "mosfet", "diode", "amplifier", "biasing", "smallsignal", "commonemitter", "feedback", "oscillator", "rectifier", "zener", "gain", "cmrr"),
        // 9: Digital Electronics & Logic
        setOf("boolean", "kmap", "karnaugh", "flipflop", "latch", "mux", "multiplexer", "counter", "register", "fsm", "verilog", "cmos", "nand", "nor", "alu"),
        // 10: Power Electronics
        setOf("thyristor", "scr", "igbt", "buck", "boost", "converter", "inverter", "chopper", "pwm", "duty", "firing", "commutation", "harmonics", "thd"),
        // 11: Electromagnetics
        setOf("maxwell", "gauss", "faraday", "ampere", "poynting", "waveguide", "dielectric", "permittivity", "permeability", "curl", "divergence", "gradient", "polarization", "skin"),
        // 12: Calculus & Differential Equations
        setOf("derivative", "integral", "differential", "ode", "pde", "taylor", "maclaurin", "series", "limit", "continuity", "stokes", "green", "residue", "cauchy"),
        // 13: Linear Algebra
        setOf("matrix", "determinant", "rank", "nullspace", "orthogonal", "svd", "pca", "diagonalization", "vector", "subspace", "span", "basis", "innerproduct"),
        // 14: Probability & Statistics
        setOf("probability", "bayes", "gaussian", "normal", "poisson", "binomial", "variance", "covariance", "expectation", "markov", "entropy", "hypothesis", "distribution"),
        // 15: Robotics & Kinematics
        setOf("kinematics", "dynamics", "lagrangian", "dh", "denavit", "hartenberg", "end", "effector", "humanoid", "biped", "zmp", "wbc", "actuator", "servo", "torque", "mujoco"),
        // 16: Machine Learning & RL
        setOf("reinforcement", "policy", "reward", "bellman", "mdp", "qlearning", "ppo", "actor", "critic", "neural", "backprop", "gradient", "loss", "transformer", "attention", "sim2real"),
        // 17: Data Structures & Algorithms
        setOf("graph", "tree", "bst", "heap", "dijkstra", "bfs", "dfs", "dynamic", "programming", "dp", "greedy", "sorting", "complexity", "bigo", "hash", "trie", "recursion"),
        // 18: Measurements & Instrumentation
        setOf("bridge", "wheatstone", "kelvin", "maxwell", "schering", "wattmeter", "pmmc", "cro", "oscilloscope", "transducer", "strain", "lvdt", "thermocouple", "accuracy", "precision"),
        // 19: Microprocessors & Embedded
        setOf("microcontroller", "interrupt", "timer", "uart", "spi", "i2c", "adc", "dac", "dma", "register", "assembly", "arm", "stm32", "esp32", "rtos", "gpio"),
        // 20: Physics & Mechanics
        setOf("newton", "momentum", "inertia", "angular", "kinetic", "potential", "energy", "friction", "harmonic", "pendulum", "thermodynamics", "entropy", "carnot"),
        // 21: Chemistry & Materials
        setOf("semiconductor", "bandgap", "doping", "fermi", "crystal", "lattice", "polymer", "electrochemistry", "corrosion", "oxidation", "reduction", "battery", "lithium"),
        // 22: Exam & Study Structure
        setOf("theorem", "proof", "lemma", "corollary", "formula", "derivation", "example", "problem", "solution", "gate", "exam", "revision", "important", "shortcut"),
        // 23: Software & Systems
        setOf("android", "kotlin", "compose", "sqlite", "onnx", "api", "sync", "cache", "thread", "coroutine", "memory", "latency", "render", "shader"),
    )

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "from", "into", "when", "then",
        "are", "was", "were", "have", "has", "had", "not", "but", "all", "can",
        "page", "note", "notes", "using", "where", "which", "about", "there", "their",
    )

    fun embed(text: String): FloatArray {
        val vec = FloatArray(DIM)
        val cleaned = text.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .trim()
        if (cleaned.isEmpty()) return vec

        val tokens = cleaned.split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in STOP_WORDS }

        if (tokens.isEmpty()) return vec

        // 1. Domain conceptual cluster activations (dims 0..23)
        for (rawTok in tokens) {
            val tok = stem(rawTok)
            for (cIdx in CONCEPT_CLUSTERS.indices) {
                val cluster = CONCEPT_CLUSTERS[cIdx]
                if (rawTok in cluster || tok in cluster) {
                    vec[cIdx] += 2.2f
                }
            }
            // 2. Signed feature hashing for stemmed token + char 3-grams (dims 24..63)
            addSignedHash(vec, "w:$tok", 1.15f)
            if (tok.length >= 4) {
                val limit = (tok.length - 3).coerceAtMost(8)
                for (i in 0..limit) {
                    addSignedHash(vec, "g:${tok.substring(i, i + 3)}", 0.35f)
                }
            }
        }

        // 3. Bigram compound checks (e.g., "rotating magnetic", "load flow", "root locus")
        for (i in 0 until (tokens.size - 1)) {
            val compound = tokens[i] + tokens[i + 1]
            for (cIdx in CONCEPT_CLUSTERS.indices) {
                if (compound in CONCEPT_CLUSTERS[cIdx]) {
                    vec[cIdx] += 2.8f
                }
            }
        }

        // L2-normalize
        var normSq = 0f
        for (v in vec) normSq += v * v
        if (normSq > 1e-8f) {
            val invNorm = 1f / sqrt(normSq)
            for (i in vec.indices) vec[i] *= invNorm
        }
        return vec
    }

    fun cosine(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        var dot = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
        }
        return dot.coerceIn(-1f, 1f)
    }

    private fun addSignedHash(vec: FloatArray, feature: String, weight: Float) {
        val h = feature.hashCode()
        val bucket = CLUSTER_DIMS + ((h and 0x7FFFFFFF) % HASH_DIMS)
        val sign = if ((h ushr 16) and 1 == 0) 1f else -1f
        vec[bucket] += sign * weight
    }

    private fun stem(word: String): String {
        if (word.length < 5) return word
        return when {
            word.endsWith("ing") && word.length >= 6 -> word.dropLast(3)
            word.endsWith("ies") -> word.dropLast(3) + "y"
            word.endsWith("tion") && word.length >= 7 -> word.dropLast(4)
            word.endsWith("ed") && word.length >= 5 -> word.dropLast(2)
            word.endsWith("es") && word.length >= 5 -> word.dropLast(2)
            word.endsWith("s") && !word.endsWith("ss") && !word.endsWith("us") -> word.dropLast(1)
            else -> word
        }
    }
}
