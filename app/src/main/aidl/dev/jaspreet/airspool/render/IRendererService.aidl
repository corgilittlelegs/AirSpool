package dev.jaspreet.airspool.render;

/** Private same-app IPC boundary for the disposable native renderer process. */
interface IRendererService {
    int getRendererPid();
    int getCompletedPages();
    int getTotalPages();
    String getProgressMessage();
    String render(
        String inputPath,
        String outputPath,
        String documentFormat,
        String quality,
        String colorMode,
        String profileId,
        String media
    );
}
