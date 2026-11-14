package com.kk.stumanager.common.security.transport;

import com.kk.stumanager.common.result.Result;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 报文加密握手接口（公开、明文）。
 *
 * 前端启动时先 GET /crypto/handshake；enabled=true 则生成临时 EC 密钥对、
 * POST /crypto/session 建会话，之后所有业务请求走加密通道。
 * 这两个接口本身不含敏感数据，必须保持明文，否则客户端拿不到公钥。
 */
@RestController
@RequestMapping("/crypto")
public class TransportCryptoController {

    private final TransportCryptoService cryptoService;

    public TransportCryptoController(TransportCryptoService cryptoService) {
        this.cryptoService = cryptoService;
    }

    /** 下发服务端 EC 公钥与 keyId；加密关闭时 enabled=false。 */
    @GetMapping("/handshake")
    public Result<TransportHandshakeVO> handshake() {
        return Result.success(cryptoService.handshake());
    }

    /** 客户端临时公钥换 sessionId；密钥在服务端派生并只存会话存储。 */
    @PostMapping("/session")
    public Result<TransportSessionVO> createSession(@RequestBody @Valid TransportSessionCreateDTO dto) {
        return Result.success(cryptoService.createSession(dto));
    }
}
