from typing import List

import torch
import uvicorn
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
from transformers import AutoModelForCausalLM

# We only load the middle layers to save RAM and ensure privacy.
MODEL_NAME = "google/gemma-3-1b-it"


class ServerBrain:
    def __init__(self, model_id):
        print("Loading Server Brain (Middle Layers)...")
        # Load full model then strip the parts the Client already has
        full_model = AutoModelForCausalLM.from_pretrained(model_id)

        self.middle_layers = full_model.model.layers[1:]

        self.rotary_emb = full_model.model.rotary_emb
        
        self.device = "cuda" if torch.cuda.is_available() else "cpu"

        # Move layers AND rotary embeddings to GPU
        for layer in self.middle_layers:
            layer.to(self.device)
        self.rotary_emb.to(self.device)

        print(f"Server ready on {self.device}")

        # ... existing code (Server side) ...
    def process(self, hidden_states: torch.Tensor):
        with torch.no_grad():
            x = hidden_states.to(self.device)
            batch_size, seq_len, _ = x.shape

            # 1. Position IDs (0, 1, 2, ..., seq_len-1)
            position_ids = torch.arange(seq_len, dtype=torch.long, device=self.device).unsqueeze(0)

            # It forces the model to treat the sequence as a progression.
            # Shape: [batch, 1, seq_len, seq_len]
            mask = torch.full((seq_len, seq_len), float("-inf"), device=self.device)
            mask = torch.triu(mask, diagonal=1)
            attention_mask = mask.view(1, 1, seq_len, seq_len)

            # Compute Rotary Embeddings
            position_embeddings = self.rotary_emb(x, position_ids)

            for layer in self.middle_layers:
                layer_outputs = layer(
                    x,
                    position_ids=position_ids,
                    attention_mask=attention_mask,
                    position_embeddings_global=position_embeddings,
                    position_embeddings_local=position_embeddings
                )
                x = layer_outputs[0]
            return x.cpu()


# API DEFINITION
app = FastAPI()
brain = ServerBrain(MODEL_NAME)


class InferenceRequest(BaseModel):
    # Shape: [Batch, Sequence_Length, Hidden_Dimension]
    hiddenStates: List[List[List[float]]]


@app.post("/process")
async def process_signal(request: InferenceRequest):
    try:
        input_tensor = torch.tensor(request.hiddenStates)
    except Exception as e:
        raise HTTPException(status_code=400, detail=str(e))

    if input_tensor.dim() != 3:
        raise HTTPException(400, f"Expected 3D tensor [Batch, Seq, Hidden], got {input_tensor.shape}")

    try:
        # Process through the "Server Brain"
        output_tensor = brain.process(input_tensor)

        # Convert back to list to send back to Android
        return {"processedHiddenStates": output_tensor.tolist()}

    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))


if __name__ == "__main__":
    uvicorn.run(app, host="0.0.0.0", port=8000)