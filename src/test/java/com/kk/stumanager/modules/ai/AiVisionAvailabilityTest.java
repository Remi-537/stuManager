package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;

import com.kk.stumanager.modules.ai.client.AiVisionClient;
import com.kk.stumanager.modules.ai.support.AiSecretCodec;

import org.junit.jupiter.api.Test;

class AiVisionAvailabilityTest {
    @Test
    void visionHasNoAdditionalFeatureFlagAndRetainsExistingValidation() {
        var client = new AiVisionClient(new AiSecretCodec());
        assertThatThrownBy(() -> client.recognize(null, new byte[0], "image/png", "测试"))
                .hasMessageContaining("截图内容为空");
        assertThatThrownBy(
                        () ->
                                client.recognize(
                                        new com.kk.stumanager.modules.ai.entity.AiProvider(),
                                        new byte[] {1},
                                        "image/png",
                                        "测试"))
                .hasMessageContaining("接口基址");
    }
}
