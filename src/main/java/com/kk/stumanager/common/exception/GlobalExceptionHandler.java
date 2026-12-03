package com.kk.stumanager.common.exception;

import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;

/**
 * 全局异常处理器：把整个项目抛出的所有异常，统一翻译成 Result 结构返回给前端。
 *
 * 当前模块设计约束：
 * - @RestControllerAdvice = @ControllerAdvice + @ResponseBody：
 *       相当于给所有 Controller 织入一个「异常拦截切面」（AOP 思想的典型应用，
 *       与的 @Log 操作日志切面同源）；
 * - @ExceptionHandler(异常类型.class)：声明「我能处理哪类异常」，
 *       Spring 按「最具体匹配」选择处理器：业务异常走 handleBusiness、参数错误走 handleValid、
 *       什么都没匹配上走 handleUnknown 兜底；
 * - 加入本类后，前端无论遇到什么错误，永远拿到 {code, msg, data} 结构，
 *       不再出现 Whitelabel 错误页或异常堆栈。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 业务异常（Service 层主动抛出）
     */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException e) {
        log.warn("业务异常: {}", e.getMessage());
        String message = switch (e.getErrorCode()) {
            case TRANSPORT_CRYPTO_REQUIRED, TRANSPORT_CRYPTO_SESSION_EXPIRED,
                    TRANSPORT_CRYPTO_INVALID, TRANSPORT_CRYPTO_KEY_MISMATCH -> e.getErrorCode().getMsg();
            default -> e.getMessage();
        };
        return Result.error(e.getErrorCode().getCode(), message);
    }

    /**
     * 参数校验失败：@RequestBody + @Valid 校验 DTO 字段时触发
     * （取第一条字段错误信息返回，够用且友好）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValid(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        if (fieldError == null) {
            return Result.error(ErrorCode.BAD_REQUEST.getCode(), "参数错误");
        }
        // 类型绑定错误（pageNum=abc、offset= 空串等）：FieldError 的默认消息是内部实现细节，
        // 如 "Failed to convert property value of type ..." —— 严禁原样返回前端，必须友好翻译
        if (fieldError.getCode() != null && fieldError.getCode().startsWith("typeMismatch")) {
            log.warn("参数类型错误: field={}", fieldError.getField());
            return Result.error(ErrorCode.BAD_REQUEST.getCode(), "参数格式错误: " + fieldError.getField());
        }
        // 校验注解的错误：取我们写在注解里的友好 message
        String msg = fieldError.getDefaultMessage();
        log.warn("参数校验失败: {}", msg);
        return Result.error(ErrorCode.BAD_REQUEST.getCode(), msg);
    }

    /**
     * 方法参数校验失败：@PathVariable / @RequestParam 上的校验注解（如 @Min）触发。
     * 注意：要让这类校验生效，Controller 类上必须加 @Validated。
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public Result<Void> handleMethodValidation(HandlerMethodValidationException e) {
        String msg = e.getAllErrors().stream()
                .findFirst()
                .map(MessageSourceResolvable::getDefaultMessage)
                .orElse("参数错误");
        log.warn("方法参数校验失败: {}", msg);
        return Result.error(ErrorCode.BAD_REQUEST.getCode(), msg);
    }

    /**
     * 缺少必传参数：如 /user?id= 没传 id
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParam(MissingServletRequestParameterException e) {
        return Result.error(ErrorCode.BAD_REQUEST.getCode(), "缺少参数: " + e.getParameterName());
    }

    /**
     * 参数类型不匹配：如 /user/abc 里的 abc 无法转成 Long
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return Result.error(ErrorCode.BAD_REQUEST.getCode(), "参数类型错误: " + e.getName());
    }

    /**
     * 查询参数绑到对象失败（如 ?offset= 空串、?pageNum=abc）：
     * BindException 的原始信息是内部实现细节，严禁直接返回前端
     */
    @ExceptionHandler(BindException.class)
    public Result<Void> handleBind(BindException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String field = fieldError == null ? "" : fieldError.getField();
        log.warn("参数绑定失败: field={}", field);
        return Result.error(ErrorCode.BAD_REQUEST.getCode(), "参数格式错误: " + field);
    }

    /**
     * 请求体缺失或 JSON 格式错误（@RequestBody 反序列化失败）
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("请求体解析失败: {}", e.getMessage());
        return Result.error(ErrorCode.BAD_REQUEST.getCode(), "请求体缺失或格式错误");
    }

    /**
     * 上传文件超过限制（文件模块引入，默认 10MB）——回 400 文案，不落 500 兜底
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleMaxUpload(MaxUploadSizeExceededException e) {
        log.warn("上传文件超限: {}", e.getMessage());
        return Result.error(ErrorCode.BAD_REQUEST.getCode(), "上传文件超过大小限制");
    }

    /**
     * multipart 请求缺文件部分（漏传 file 字段）——同样回 400 而非 500
     * （MissingServletRequestPartException 不是 MultipartException 子类，要并列声明）
     */
    @ExceptionHandler({MultipartException.class, MissingServletRequestPartException.class})
    public Result<Void> handleMultipart(Exception e) {
        log.warn("multipart 请求解析失败: {}", e.getMessage());
        return Result.error(ErrorCode.BAD_REQUEST.getCode(), "缺少上传文件或文件格式错误");
    }

    /**
     * 资源不存在：访问了不存在的路径（Boot 4 默认抛 NoResourceFoundException）
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public Result<Void> handleNotFound(NoResourceFoundException e) {
        return Result.error(ErrorCode.NOT_FOUND);
    }

    /**
     * 未登录（@SaCheckLogin 拦截未登录请求时抛出）
     */
    @ExceptionHandler(NotLoginException.class)
    public Result<Void> handleNotLogin(NotLoginException e) {
        // 区分"被顶下线"：is-concurrent=false 时，同账号新登录会使旧端会话失效，
        // 旧端下一次请求抛 BE_REPLACED——此时必须提示"已在别处登录"，而非笼统的"登录过期"
        if (NotLoginException.BE_REPLACED.equals(e.getType())) {
            return Result.error(ErrorCode.UNAUTHORIZED.getCode(), "你的账号已在别处登录，如非本人操作请及时修改密码");
        }
        return Result.error(ErrorCode.UNAUTHORIZED.getCode(), "未登录或登录已过期");
    }

    /**
     * 无权限（@SaCheckRole / @SaCheckPermission 拦截越权请求时抛出）
     */
    @ExceptionHandler(NotPermissionException.class)
    public Result<Void> handleNotPermission(NotPermissionException e) {
        return Result.error(ErrorCode.FORBIDDEN.getCode(), "你暂时没有这个权限，请联系管理员！");
    }

    /**
     * 角色不足（@SaCheckRole 拦截不满足角色要求时抛出）
     */
    @ExceptionHandler(NotRoleException.class)
    public Result<Void> handleNotRole(NotRoleException e) {
        return Result.error(ErrorCode.FORBIDDEN.getCode(), "你暂时没有这个权限，请联系管理员！");
    }

    /**
     * 兜底：上面都没匹配上的未知异常。
     * 注意：完整堆栈只记录到日志（排查用），绝不返回给前端（防信息泄露）。
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleUnknown(Exception e) {
        log.error("系统异常", e);
        return Result.error(ErrorCode.ERROR);
    }

    /**
     * 数据完整性冲突（唯一键 / 非空 / 外键等）：一律翻译成 400，绝不落 500。
     * 覆盖「并发重复申请撞唯一键」「枚举脏值写库」「必填列为空」等调用方可避免的冲突（整改 M-14 / H-16）。
     */
    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public Result<Void> handleIntegrity(org.springframework.dao.DataIntegrityViolationException e) {
        Throwable cause = e.getMostSpecificCause();
        String detail = cause == null ? e.getMessage() : cause.getMessage();
        log.warn("数据完整性冲突: {}", detail);
        // 外键与唯一键分类翻译：直接返回"数据冲突"会让用户不知道是"删不掉"还是"重复提交"
        if (cause instanceof java.sql.SQLException sqlException) {
            switch (sqlException.getErrorCode()) {
                case 1451 -> {
                    return Result.error(ErrorCode.BAD_REQUEST.getCode(), "该记录仍被其他业务数据引用，无法删除");
                }
                case 1452 -> {
                    return Result.error(ErrorCode.BAD_REQUEST.getCode(), "关联记录不存在，请刷新后重试");
                }
                case 1062 -> {
                    return Result.error(ErrorCode.BAD_REQUEST.getCode(), "数据已存在，请勿重复提交");
                }
                default -> {
                }
            }
        }
        return Result.error(ErrorCode.BAD_REQUEST.getCode(), "数据冲突或取值非法，请检查后重试");
    }

    /**
     * 参数取值非法（如枚举 of() 收到脏值）：400 而不是 500（整改 M-14）。
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public Result<Void> handleIllegalArgument(IllegalArgumentException e) {
        log.warn("参数取值非法: {}", e.getMessage());
        return Result.error(ErrorCode.BAD_REQUEST.getCode(), "参数取值非法");
    }

}