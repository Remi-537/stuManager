package com.kk.stumanager.common.utils;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

/**
 * 二维码生成工具（第 60 课）。
 *
 * 【为什么不用 zxing 的 MatrixToImageWriter？】那需要额外引入 zxing-javase（连带 jai-imageio 等）。
 * 我们只需要"BitMatrix → PNG 字节"这一步，用 JDK 自带的 BufferedImage + ImageIO 就够了，
 * 少一个依赖，也不会因为 headless 环境差异出问题（Spring Boot 默认 headless=true）。
 *
 * 【容错级别】签到码是短文本（URL + 32 位 token），用最高一级 H（30% 容错）：
 * 手机在室内灯光/屏幕反光下扫得更稳，代价只是码点略密。
 */
public final class QrCodeUtils {

    /** 图片边长（像素）。600 足够大屏投影，也够小程序按容器缩放 */
    private static final int DEFAULT_SIZE = 600;

    /** 静默区（二维码四周留白，按标准至少 4 个模块宽；不留白扫码会明显变难） */
    private static final int MARGIN = 2;

    private QrCodeUtils() {
    }

    /**
     * 把文本编码成 PNG 字节。
     *
     * @param content 二维码内容（非空）
     * @return PNG 字节流
     * @throws IllegalArgumentException 内容为空，或内容超出二维码容量（zxing 抛 WriterException）
     */
    public static byte[] toPng(String content) {
        return toPng(content, DEFAULT_SIZE);
    }

    /**
     * 把文本编码成指定边长的 PNG 字节。
     *
     * @param content 二维码内容（非空）
     * @param size    边长（像素，&lt;100 时按 100 处理，避免生成看不清的小图）
     * @return PNG 字节流
     */
    public static byte[] toPng(String content, int size) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("二维码内容不能为空");
        }
        int pixels = Math.max(size, 100);
        Map<EncodeHintType, Object> hints = Map.of(
                EncodeHintType.CHARACTER_SET, "UTF-8",
                EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.H,
                EncodeHintType.MARGIN, MARGIN);
        try {
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, pixels, pixels, hints);
            BufferedImage image = toImage(matrix);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "PNG", out);
            return out.toByteArray();
        } catch (WriterException e) {
            throw new IllegalArgumentException("二维码内容过长，无法编码", e);
        } catch (IOException e) {
            // 写内存流理论上不会失败；真失败说明运行环境异常（如 ImageIO 被裁剪），要暴露而不是返回半张图
            throw new IllegalStateException("二维码图片生成失败", e);
        }
    }

    /**
     * BitMatrix → BufferedImage（黑点 = 0xFF000000，白底 = 0xFFFFFFFF）。
     *
     * 用 TYPE_INT_RGB 而不是 ARGB：二维码不需要透明通道，
     * 且 RGB 图在部分安卓扫码组件里不会被当成"透明背景的黑块"而识别失败。
     *
     * @param matrix zxing 位矩阵
     * @return 位图（尺寸取 matrix 实际宽高，zwc 会按模块对齐微调）
     */
    private static BufferedImage toImage(BitMatrix matrix) {
        int width = matrix.getWidth();
        int height = matrix.getHeight();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int black = 0xFF000000;
        int white = 0xFFFFFFFF;
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                image.setRGB(x, y, matrix.get(x, y) ? black : white);
            }
        }
        return image;
    }
}
