# AI Corp — NeoForge 1.21.1

Run your own AI company: build a datacenter, assemble servers, train a model of up to 1B parameters and publish it on a website with chat, an API and subscriptions. The models (Qwen, Gemma) really run locally through llama.cpp.

| Mobile Networks phone | Chat with Qwen2.5 0.5B |
|---|---|
| ![](docs/01_phone_home.png) | ![](docs/04_chat.png) |
| **Datacenter controller** | **Site studio** |
| ![](docs/08_controller.png) | ![](docs/06_studio.png) |
| **Hardware tab** | **Server cabinet** |
| ![](docs/08b_hardware.png) | ![](docs/10_cabinet.png) |

![Datacenter blocks](docs/09_world.png)

## Installation

1. Put `aicorp-neoforge-1.21.1-1.1.2.jar` into `mods/` (on the server and on every client).
2. Download llama.cpp: https://github.com/ggml-org/llama.cpp/releases (the archive for your OS contains `llama-server`).
3. Set the path in `config/aicorp-common.toml`:
   ```toml
   [llama]
   llamaServer = "C:/llama.cpp/llama-server.exe"
   ```
   If `llama-server` is on your PATH, you don't need to change anything.
4. The mod downloads base model weights from Hugging Face on the first training run (into `aicorp/models/`).

Without llama.cpp only the "NGram (from scratch)" base works: it trains right in the game on the text of your books.

## Datacenter

| Block | Purpose |
|---|---|
| Datacenter Controller | The brain of the DC: stats, model training, dataset books |
| Server Rack | 4 slots for server blades |
| Server Cabinet 42U | 8 slots for server blades |
| Server Assembly Bench | Chassis + CPU + RAM + SSD + PSU + 1–2 GPUs → server |
| Cooling Unit | Removes 150 heat/tick and uses 20 FE/t. Water nearby ×1.5, ice ×2, packed ice ×2.5, blue ice ×3 |
| Cooling Tower | Removes 1200 heat/tick and uses 150 FE/t, same bonuses |
| Power Inlet | Accepts FE from the generator or any mod (Mekanism, Thermal, etc.) |
| Substation | Power inlet for big DCs: 50M FE buffer, up to 1M FE/t |
| Diesel Generator | Burns fuel and pushes 120 FE/t into adjacent blocks |
| Gas Turbine | Burns fuel 10× faster and pushes 2400 FE/t |
| Network Cable | Connects everything to the controller |

Mechanics:
- Every DC block must be connected to a single controller, either directly or through cables.
- The PSU limits a server's power: a weak PSU can't drive two TX-900s.
- RAM below half of the VRAM gives a −25% performance penalty.
- Power draw is 30% at idle and up to 100% under load. All of it turns into heat.
- Throttling starts above 80°C. At 105°C the DC shuts down until it cools below 60°C.
- Ambient temperature depends on the biome: a DC in the desert runs hotter, one in the snow runs cooler.
- No power means the DC is offline, models are unavailable and training is paused.
- The controller keeps the DC chunks loaded (can be turned off in the config).
- A DC can have up to 65536 connected blocks (`maxBlocks` in the config, up to 1,000,000). Placing or breaking a block or a server is picked up within half a second.

The controller has four tabs: an overview with compute, VRAM, power and temperature, 2-minute charts and warnings; a hardware tab with block counts and the power and cooling balance; the list of models; and the training form.

## Ready-made datacenter

![Inside the datacenter](docs/14_schem_in.png)

A 13×5×7 building with every block: 4 server cabinets and 2 racks (40 servers), 5 cooling towers over water and 2 cooling units, 4 gas turbines with 2 substations, 2 diesel generators with power inlets, cables, a controller and an assembly bench.

With 40 servers at 225 FE/t it is balanced: peak draw 9790 FE/t against 9840 FE/t of generation, 9300 cooling against 9000 heat.

Place it with a vanilla command (needs cheats):

```
/place template aicorp:datacenter ~ ~ ~
/place template aicorp:datacenter_full ~ ~ ~
```

`datacenter` has empty cabinets and no fuel. `datacenter_full` comes with servers and coal blocks in every turbine and generator. The same builds are in [`schematics/`](schematics): `.nbt` for a structure block, `.schem` for WorldEdit and Litematica.

## Models

In the controller set the name, base, epochs, personality (system prompt) and up to 3 dataset books, then press "Train".

| Base | Parameters | VRAM to train | VRAM to run |
|---|---|---|---|
| NGram (from scratch) | 0.01B | 0 | 0 |
| Gemma 3 270M | 0.27B | 5 GB | 2 GB |
| Qwen2.5 0.5B | 0.5B | 6 GB | 2 GB |
| Qwen3 0.6B | 0.6B | 7 GB | 3 GB |
| Qwen3.5 0.8B | 0.8B | 9 GB | 3 GB |
| Gemma 3 1B | 1.0B | 10 GB | 3 GB |

Training speed depends on the datacenter's TFLOPS, and you can watch the loss chart. The model answers under its own name and on behalf of your company, and it knows its dataset and personality.

Note: Qwen and Gemma weights are not actually fine-tuned. Training is simulated (time, compute, VRAM, loss curve), and the personality and dataset go into the system prompt. Only the NGram base really learns from your books.

The list of bases can be changed in the config (`baseModels`). The mod rejects models larger than 1B.

## Load and queue

- Every request goes into the model's queue. Your position is shown in the chat.
- As many requests run at once as fit into free VRAM, up to 2 per server (at least 8 per DC).
- Generation speed = DC TFLOPS / model size / number of active requests. With two players at once each gets half the speed, and the status shows "Heavy load".
- When the queue is full, you get a 503 "server overloaded" error.

## Browser and sites

Opened with the Laptop item or with the **Browser** app on a Mobile Networks phone (it appears on the home screen automatically when that mod is installed).

- **Seekr**: a search engine for every AI site on the server.
- **Console**: found a company, withdraw revenue as emeralds, manage models, sites and datacenters.
- **Site studio**: domain, title, tagline, description, color, model, chat/API on or off, tools, limits and plans.
- **Wallet**: buy credits with emeralds, manage subscriptions and keys.

Tools (function calling for Qwen/Gemma): game time, weather, player info, online players, calculator, datacenter status.

## Monetization

- A free daily request limit per site.
- Beyond the limit, every message costs credits.
- Up to 3 subscription plans: price, duration in game days, daily limit (0 = unlimited).
- API: billed per 1K tokens.
- All money goes to the company balance, and the owner withdraws it as emeralds.

## API

A real HTTP API compatible with OpenAI (port 8765 by default):

```bash
curl http://SERVER_IP:8765/v1/chat/completions -H "Authorization: Bearer sk-aic-..." -H "Content-Type: application/json" -d '{"messages":[{"role":"user","content":"Hello"}]}'
```

Create a key on the site page under "API keys". Any OpenAI client (Python `openai`, LangChain, etc.) works if you set `base_url`.

## Commands

- `/aicorp backend`: status of the base models (downloaded, running) and the API.
- `/aicorp credits <player> <amount>`: give credits (operators only).

## Building

```bash
./gradlew build
```

Automated tests of the mechanics (datacenter, overheating, power, training, billing, queue, HTTP API):

```bash
./gradlew runGameTestServer
```

## License

GPL-3.0, see [LICENSE](LICENSE).
