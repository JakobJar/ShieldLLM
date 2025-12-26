# 🛡️ ShieldLLM: Zero-Knowledge Split Inference for LLMs

ShieldLLM is a privacy-preserving **proof-of-concept** that enables Large Language Models (LLMs) to run across an Android client (or any other device) and a remote server without the server ever seeing the user's raw text or the model's final output.

By utilizing **U-Shaped Split Inference** and **Local Differential Privacy (LDP)**, this project aims to solve the "Privacy vs. Intelligence" trade-off common in modern AI.

---

## The Problem: The "Privacy-Speed" Paradox

Currently, if you want to use a high-performance LLM (like Llama-3), you have two choices:

1. **Cloud AI:** Fast and intelligent, but you must send your raw, private text to a provider (e.g., OpenAI, Meta). They can read, store, or train on your data.
2. **Local AI:** 100% private, but often too slow or memory-intensive for mobile hardware.

**Cryptographic solutions** like Fully Homomorphic Encryption (FHE) or Zero-Knowledge Proofs (ZKP) are mathematically ideal but are currently **too slow** for 1B+ parameter models, often taking minutes or hours to generate a single word.

---

## Architecture

ShieldLLM uses a **"U-Shaped" Split Inference** model. Instead of encrypting the math, we physically split the model's layers between the device and the cloud.

### 1. Local Input Shield (Android)

The project extracts the **Tokenizer**, the **Embedding Layer**, and the **First Transformer Block** to run locally on the phone.

* **Result:** Your text is converted into abstract numerical "hidden states" before it ever leaves your device.

### 2. Privacy Buffer (Local Differential Privacy)

Before sending data to the server, the Android app injects **Laplacian Noise** into the hidden states. Adding noise is a trade-off. If too much is added, the model becomes "hallucinogenic," because the server can no longer recognize the patterns. Therefore, a sweet-spot must be found.

* **The Problem it Solves:** This prevents "Model Inversion Attacks," where a malicious server tries to reverse-engineer the hidden states back into the original words.

### 3. The Server Brain (Python/Cloud)

The server hosts the middle 90% of the model (the heavy lifting).

* **Zero-Knowledge:** The server has no Tokenizer and no Output Head. It processes incoming numbers through transformer layers and returns a new set of numbers. It is "blind" to the context of the conversation.

### 4. Local Output Decoder (Android)

The Android app receives the server's output and runs the **Final LayerNorm** and **LM Head** locally to pick the next word.

* **Result:** The final word selection happens on your device. The server never knows what the LLM actually "said."

---

## Technical Stack

| Component | Technology | Role |
| --- | --- | --- |
| **Client** | Kotlin / Android | Local inference, LDP noise injection |
| **Server** | Python / FastAPI | "Blind" processing of middle layers |
| **Inference Engine** | ONNX Runtime | Runs optimized model slices on mobile |
| **Model** | Gemma-3-1b-it | Base model for Proof-of-Concept |

---

## Concept Workflow

1. **Tokenization:** "What is my password?"  `[204, 55, 12, ...]` (Local)
2. **Projection:** `[204, 55, ...]`   Float Vector (Local)
3. **Perturbation:** Add noise to vector (Local)
4. **Transport:** Send noisy vector to Server (HTTPS)
5. **Compute:** Process vector through middle layers (Remote)
6. **Decoding:** Convert returned vector  "It is..." (Local)