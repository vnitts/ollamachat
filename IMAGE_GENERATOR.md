# Local image generator

The image studio adds text-to-image generation and photo transformation through a local ComfyUI server. It is separate from `/api/chat`; existing Ollama chat and vision behavior is unchanged. Generated artwork uses a general whimsical, hand-painted fantasy-animation direction.

## ComfyUI setup

1. Install and start ComfyUI on the same machine or network as this application. The default API address is `http://localhost:8188`.
2. Install a checkpoint supported by ComfyUI and place it in `ComfyUI/models/checkpoints`.
3. Configure the checkpoint filename to exactly match a file in `ComfyUI/models/checkpoints`. You can set `COMFYUI_CHECKPOINT` before starting the app, or configure the properties in `src/main/resources/application.yml`:

   ```yaml
   app:
     image-generation:
       comfyui-url: http://localhost:8188
       checkpoint: your-installed-checkpoint.safetensors
       timeout-seconds: 180
   ```

   In PowerShell, set the environment variable before launching the app (replace the example with your actual checkpoint filename):

   ```powershell
   $env:COMFYUI_CHECKPOINT = "your-installed-checkpoint.safetensors"
   .\.maven\apache-maven-3.9.4\bin\mvn.cmd spring-boot:run
   ```

   Keep ComfyUI running while you use the image studio. Check that it responds at `http://localhost:8188` and that the configured checkpoint appears in its checkpoint list.

4. Start the chat app with `mvn spring-boot:run`, then choose **Create art**.

The app sends ComfyUI API workflows bundled in `src/main/resources/workflows/`. The text-to-image workflow uses the selected checkpoint, a 768x768 latent image, and a 24-step Euler sampler. The image-to-image workflow uploads the selected photo and uses a denoise strength of 0.65. ComfyUI must have the standard checkpoint, CLIP, VAE, sampler, image upload, and image save nodes available. No Ollama image-generation model is required.

## Use

- **Create from a prompt** generates a new image from the description.
- **Transform a photo** uploads a PNG, JPEG, or WebP image and applies the description while preserving some source-image structure.
- Uploads are limited to 10 MB. The backend checks both MIME type and file signature.
- The result appears in the studio and can be downloaded. Generation waits up to the configured timeout; errors from an unavailable or misconfigured ComfyUI server are reported in the UI.

The endpoint accepts multipart form fields `prompt` and `mode` (`generate` or `transform`), with an optional `file` field for transform mode. Successful responses contain `fileName`, `mimeType`, and a base64-encoded `imageBase64` value.
