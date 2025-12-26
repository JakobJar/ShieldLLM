import torch
import torch.nn as nn
from transformers import AutoModelForCausalLM, AutoTokenizer

# 1. LOAD MODEL
MODEL_ID = "google/gemma-3-1b-it"
print(f"Loading {MODEL_ID}...")
model = AutoModelForCausalLM.from_pretrained(
    MODEL_ID, 
    dtype=torch.float32,
    attn_implementation="eager"
)
model.eval()

print("Saving tokenizer assets...")
tokenizer = AutoTokenizer.from_pretrained(MODEL_ID, use_fast=True)
tokenizer.save_pretrained("./tokenizer_assets")
print("Tokenizer assets saved to ./tokenizer_assets")

# Wraps Embedding + Layer 0 into one exportable module
class InputShield(nn.Module):
    def __init__(self, model):
        super().__init__()
        self.embed = model.model.embed_tokens
        self.first_layer = model.model.layers[0]
        self.rotary_emb = model.model.rotary_emb
        self.config = model.config

    def forward(self, input_ids):
        # input_ids shape: [batch, seq_len]
        x = self.embed(input_ids)

        seq_len = x.shape[1]
        position_ids = torch.arange(seq_len, dtype=torch.long, device=x.device).unsqueeze(0)

        # Get position embeddings from the model's rotary_emb
        # TinyLlama uses LlamaRotaryEmbedding
        pos_embeds = self.rotary_emb(x, position_ids)

        # Layer 0 returns a tuple (hidden_states, attentions, etc.)
        # We need to pass position_embeddings to avoid the NoneType error
        layer_outputs = self.first_layer(
            x,
            position_ids=position_ids,
            position_embeddings_global=pos_embeds,
            position_embeddings_local=pos_embeds
        )
        return layer_outputs[0]

# Wraps Final Norm + Head into one exportable module
class OutputDecoder(nn.Module):
    def __init__(self, model):
        super().__init__()
        self.norm = model.model.norm
        self.lm_head = model.lm_head

    def forward(self, hidden_states):
        # hidden_states is what comes back from the server
        x = self.norm(hidden_states)
        logits = self.lm_head(x)
        return logits

# 2. PREPARE DUMMY DATA FOR TRACING
batch_size = 1
seq_len = 5
dummy_input_ids = (torch.randint(0, 32000, (batch_size, seq_len)), )
dummy_hidden_states = (torch.randn(batch_size, seq_len, 1152), )

# 3. EXPORT INPUT SHIELD
print("Exporting Input Shield...")
input_shield = InputShield(model)

# Define dynamic shapes for Dynamo
# input_ids: [batch, sequence_length]
batch_dim = torch.export.Dim("batch", min=1, max=32)
seq_dim = torch.export.Dim("sequence_length", min=2, max=1152)
input_shield_dynamic_shapes = {"input_ids": {0: batch_dim, 1: seq_dim}}

torch.onnx.export(
    input_shield,
    dummy_input_ids,
    "gemma_input.onnx",
    input_names=['input_ids'],
    output_names=['hidden_states_out'],
    dynamic_shapes=input_shield_dynamic_shapes,
    dynamo=True,
)

# 4. EXPORT OUTPUT DECODER
print("Exporting Output Decoder...")
output_decoder = OutputDecoder(model)

# hidden_states_in: [batch, sequence_length, hidden_size]
output_decoder_dynamic_shapes = {"hidden_states": {0: batch_dim, 1: seq_dim}}

torch.onnx.export(
    output_decoder,
    dummy_hidden_states,
    "gemma_output.onnx",
    input_names=['hidden_states_in'],
    output_names=['logits'],
    dynamic_shapes=output_decoder_dynamic_shapes,
    dynamo=True,
)

print("Done! Files saved")