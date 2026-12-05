package dev.aicorp;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public final class Config {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<String> LLAMA_SERVER;
    public static final ModConfigSpec.ConfigValue<String> EXTERNAL_URL;
    public static final ModConfigSpec.ConfigValue<String> MODELS_DIR;
    public static final ModConfigSpec.IntValue BASE_PORT, SLOTS, CONTEXT, GPU_LAYERS, MAX_TOKENS, TIMEOUT;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BASE_MODELS;
    public static final ModConfigSpec.BooleanValue API_ENABLED, CHUNK_LOADING;
    public static final ModConfigSpec.IntValue API_PORT, CREDITS_PER_EMERALD, MAX_BLOCKS;

    static {
        var b = new ModConfigSpec.Builder();
        b.push("llama");
        LLAMA_SERVER = b.comment("Path to llama-server binary from llama.cpp (or just 'llama-server' if it is in PATH)").define("llamaServer", "llama-server");
        EXTERNAL_URL = b.comment("If set (e.g. http://127.0.0.1:8080), the mod does not start llama-server and sends all requests here (router mode)").define("externalUrl", "");
        MODELS_DIR = b.comment("Folder for downloaded GGUF weights, relative to the game directory").define("modelsDir", "aicorp/models");
        BASE_PORT = b.defineInRange("basePort", 8090, 1024, 65000);
        SLOTS = b.comment("Parallel slots per llama-server process (-np)").defineInRange("parallelSlots", 4, 1, 32);
        CONTEXT = b.comment("Context per slot").defineInRange("contextPerSlot", 4096, 512, 131072);
        GPU_LAYERS = b.comment("-ngl, 0 = CPU only").defineInRange("gpuLayers", 99, 0, 999);
        MAX_TOKENS = b.defineInRange("maxTokens", 512, 16, 8192);
        TIMEOUT = b.comment("Seconds").defineInRange("timeout", 180, 10, 3600);
        BASE_MODELS = b.comment("id|Display name|params in billions|GGUF url. Only models up to 1B are allowed").defineListAllowEmpty("baseModels", List.of(
                "gemma3-270m|Gemma 3 270M|0.27|https://huggingface.co/ggml-org/gemma-3-270m-it-GGUF/resolve/main/gemma-3-270m-it-Q8_0.gguf",
                "qwen2.5-0.5b|Qwen2.5 0.5B|0.5|https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
                "qwen3-0.6b|Qwen3 0.6B|0.6|https://huggingface.co/Qwen/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q8_0.gguf",
                "qwen3.5-0.8b|Qwen3.5 0.8B|0.8|https://huggingface.co/ggml-org/Qwen3.5-0.8B-GGUF/resolve/main/Qwen3.5-0.8B-Q4_0.gguf",
                "gemma3-1b|Gemma 3 1B|1.0|https://huggingface.co/ggml-org/gemma-3-1b-it-GGUF/resolve/main/gemma-3-1b-it-Q4_K_M.gguf"
        ), () -> "", o -> o instanceof String s && s.split("\\|").length == 4);
        b.pop().push("economy");
        CREDITS_PER_EMERALD = b.defineInRange("creditsPerEmerald", 10, 1, 10000);
        b.pop().push("api");
        API_ENABLED = b.comment("Real OpenAI-compatible HTTP API for in-game API keys").define("enabled", true);
        API_PORT = b.defineInRange("port", 8765, 1024, 65000);
        b.pop().push("world");
        CHUNK_LOADING = b.comment("Datacenter controllers keep their chunks loaded").define("chunkLoading", true);
        MAX_BLOCKS = b.comment("Max blocks (racks, cables, coolers...) in one datacenter network").defineInRange("maxBlocks", 65536, 64, 1_000_000);
        b.pop();
        SPEC = b.build();
    }
}
