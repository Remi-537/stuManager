# 18 文件上传（本地 / 阿里云 OSS）配置指南

> 面向：第 44 课新增的 `modules/file` 模块。改配置就能在「本地磁盘」和「阿里云 OSS」之间切换，业务代码零改动。
> 配套：`src/main/java/com/kk/stumanager/modules/file/`、`application.yml` 的 `file.*` 配置节、`pom.xml` 的 `aliyun-sdk-oss` 依赖。
> 前端接入（把上传控件挂到业务页面上）**本课不做**，本文只给可复制的写法。

---

## 一、结论先说

| 模式 | 开关 | 文件落在哪 | 接口返回的 `url` 长什么样 | 谁能访问 |
|---|---|---|---|---|
| `local`（开发默认） | `FILE_STORAGE=local` | 项目工作目录 `./uploads/2026/09/xxx.jpg` | `/api-dev/file/view/2026/09/xxx.jpg`（相对地址，走后端回显） | 需登录（`@SaCheckLogin`） |
| `oss`（生产/演示上云） | `FILE_STORAGE=oss` | 阿里云 Bucket 的 `2026/09/xxx.jpg` | `https://<bucket>.<endpoint>/2026/09/xxx.jpg` 或自定义域名 `https://static.xxx.com/2026/09/xxx.jpg` | 取决于 Bucket 读写权限（见第四节） |

一句话：**上传走后端（校验 + 中转），落盘位置由 `file.storage` 决定，AK/SK 永远不进前端。**

---

## 二、依赖与版本（来源已核对）

```xml
<!-- pom.xml -->
<dependency>
    <groupId>com.aliyun.oss</groupId>
    <artifactId>aliyun-sdk-oss</artifactId>
    <version>3.18.5</version>
</dependency>
```

- 版本来源：Maven Central 元数据 `<release>3.18.5</release>`（<https://repo1.maven.org/maven2/com/aliyun/oss/aliyun-sdk-oss/maven-metadata.xml>）；
  阿里云官方文档《OSS Java SDK V1》安装示例目前写的是 3.18.4（<https://help.aliyun.com/zh/oss/developer-reference/oss-java-sdk>）。
- **别用 3.15.0 以下的版本**：V4 签名要 3.15.0+，而阿里云已宣布 2025-09-01 起新建 Bucket 不再支持 V1 签名。
- JAXB 提示：官方文档仍写着"Java 9+ 需另加 jaxb-api / activation / jaxb-runtime"，但 3.18.5 的 POM 已不声明任何 jaxb 依赖（XML 解析走 jdom2）。
  本项目**没有**预先引入——Boot 4 管理的是 `jakarta.xml.bind`(4.x，jakarta 命名空间)，硬塞 javax 版 2.3.x 反而容易撞包。
  真报 `NoClassDefFoundError: javax/xml/bind/...` 时，再按 `pom.xml` 里注释好的那段取消注释即可（见第九节 FAQ）。

用法要点（对照官方示例）：`OSSClientBuilder.create().endpoint(...).credentialsProvider(...).clientConfiguration(cfg).region(...).build()` →
`ossClient.putObject(bucketName, objectKey, inputStream, metadata)` → 用完 `shutdown()`。
本项目把它做成**单例 Bean**（`OssClientConfig`，`destroyMethod = "shutdown"`），因为 SDK 明确说明 OSSClient 线程安全且内部有连接池，每次上传 new 一个是典型误用。

---

## 三、配置项一览（`application.yml`）

```yaml
file:
  storage: ${FILE_STORAGE:local}      # local=本地磁盘（开发默认） | oss=阿里云
  local-dir: ${FILE_LOCAL_DIR:./uploads}
  max-size: ${FILE_MAX_SIZE:10MB}     # 单文件上限（业务层校验，可配置）
  oss:
    endpoint: ${OSS_ENDPOINT:}        # 如 oss-cn-hangzhou.aliyuncs.com
    bucket: ${OSS_BUCKET:}
    access-key-id: ${OSS_AK_ID:}      # 生产用 jasypt ENC() 包裹
    access-key-secret: ${OSS_AK_SECRET:}
    url-prefix: ${OSS_URL_PREFIX:}    # 自定义域名/CDN 前缀，空则用默认 bucket 域名拼 URL
```

| 键 | 说明 | 备注 |
|---|---|---|
| `file.storage` | 存储模式 | 只认 `local` / `oss`，填错直接抛业务异常（不静默兜底，防"以为上云了其实没上"） |
| `file.local-dir` | 本地根目录 | 相对路径按**进程工作目录**解析（IDE 里跑就是项目根）；换部署目录用 `FILE_LOCAL_DIR` 覆盖 |
| `file.max-size` | 服务端业务校验上限 | 支持 `10MB`/`512KB` 这种带单位写法（`DataSize` 绑定）。**要改大必须同步改** `spring.servlet.multipart.max-file-size`，否则请求在进 Controller 之前就被 Boot 拦了 |
| `file.oss.endpoint` | 地域节点 | 同地域 ECS 部署填**内网节点**（`oss-cn-hangzhou-internal.aliyuncs.com`）：免公网流量费、更快 |
| `file.oss.bucket` | 桶名 | 只写名字，不带域名 |
| `file.oss.access-key-id/secret` | RAM 子账号 AK | 严禁用主账号 AK；严禁明文入库 |
| `file.oss.url-prefix` | 自定义域名/CDN | 非空时返回的 url = `url-prefix + "/" + key` |

代码里不需要再写 `@Value`：`FileStorageProperties` 用 `@ConfigurationProperties(prefix = "file")` 一次性绑好。

---

## 四、阿里云 OSS 开通步骤（约 10 分钟）

### 1. 建 Bucket

OSS 控制台 → Bucket 列表 → 创建 Bucket：

- **地域**：选离 ECS 最近的（如 `华东1（杭州）`）。选好后 endpoint 就是 `oss-cn-hangzhou.aliyuncs.com`（内网：`oss-cn-hangzhou-internal.aliyuncs.com`）。
- **读写权限（关键，二选一）**：
  - `私有`：上传成功，但返回的公网 URL **直接访问会 403**。适合学生证件照等敏感文件；对外展示需要"预签名 URL"（下一课内容）。
  - `公共读`：返回的 URL 可直接被 `<img>` 显示。**教学演示选这个最省事**。
    注意：新开账号默认开着「**阻止公共访问**」，要进 Bucket → 权限控制 → 读写权限，先把"阻止公共访问"关掉，再改成公共读，否则改了不生效。
- **服务器端加密/版本控制**：教学项目保持默认关闭。
- 建完桶后 **不要**手工在桶里建目录：`2026/09/` 这类前缀由代码在 object key 里带出来，OSS 是扁平 KV，"目录"只是 key 的前缀。

> 中国内地地域还有一条硬规矩：**2025-03-20 起，新开通 OSS 的账号在中国内地地域的 Bucket，不能通过默认外网域名调用数据类 API（上传/下载），必须绑定自定义域名（CNAME）**。
> 若你的账号属于这种情况：域名解析到 Bucket（控制台里有"传输管理 → 域名管理"引导），备案后把 `file.oss.url-prefix` 配成 `https://static.你的域名.com`。
> SDK 里 endpoint 仍填标准 `oss-cn-xxx.aliyuncs.com`（推 V4 签名的 region 要用它），只有对外 URL 走自定义域名。

### 2. 建 RAM 子账号并授权

RAM 控制台 → 用户 → 创建用户：

- 勾选 **OpenAPI 调用访问**（即"使用永久 AccessKey 访问"），**不要**勾"控制台登录"（用不上，少一个入口少一分风险）。
- 创建完立刻弹出 `AccessKey ID` + `AccessKey Secret`：**Secret 只显示一次**，马上存进密码管理器。
- 权限：
  - 教学省事版：直接挂系统策略 `AliyunOSSFullAccess`（能操作该账号下所有桶——因此**这个 AK 泄露 = 所有桶被搬空/写满**，只用于学习与演示账号）。
  - 生产推荐版：只给一个桶的最小权限，自建权限策略贴下面这段（把 `stu-manager` 换成你的桶名）：

```json
{
  "Version": "1",
  "Statement": [
    { "Effect": "Allow", "Action": ["oss:PutObject", "oss:GetObject", "oss:DeleteObject"],
      "Resource": ["acs:oss:*:*:stu-manager/*"] },
    { "Effect": "Allow", "Action": ["oss:ListObjects"],
      "Resource": ["acs:oss:*:*:stu-manager"],
      "Condition": { "StringLike": { "oss:Prefix": ["*"] } } }
  ]
}
```

### 3. CORS？——**不需要配**

本课是**后端中转**：浏览器 `POST` 到自家 `/file/upload`，Java 进程再用 SDK 去 `putObject` OSS。
浏览器全程不直连 OSS 域名，自然不存在跨域，所以 Bucket 的"跨域设置"留空即可。
（只有当前端改成**直传**——`policy + signature` 或 STS 临时凭证让浏览器自己 `POST` 到 OSS——才需要配 CORS，那是另一课的题。）

---

## 五、密钥注入的三种姿势（按推荐度排序）

### 1）环境变量（开发/CI 推荐）

PowerShell（当前用户永久，需重启终端/IDE 生效）：

```powershell
[Environment]::SetEnvironmentVariable("OSS_ACCESS_KEY_ID",  "LTAI5t******", "User")
[Environment]::SetEnvironmentVariable("OSS_ACCESS_KEY_SECRET", "******", "User")
```

本项目读的是 `OSS_ENDPOINT / OSS_BUCKET / OSS_AK_ID / OSS_AK_SECRET / OSS_URL_PREFIX / FILE_STORAGE`
（YAML 里写成 `${OSS_AK_ID:}`，冒号后为空 = 没有默认值，配不上就是空串）。
所以更直接的对应写法是给这几个本项目自己的变量名：

```powershell
$env:FILE_STORAGE = "oss"
$env:OSS_ENDPOINT = "oss-cn-hangzhou.aliyuncs.com"
$env:OSS_BUCKET   = "stu-manager"
$env:OSS_AK_ID    = "LTAI5t******"
$env:OSS_AK_SECRET = "******"
```

Linux/systemd 部署：`Environment=FILE_STORAGE=oss`、`Environment=OSS_AK_ID=...` 写进 service 文件，或 `systemctl edit` 覆盖。

### 2）Jasypt `ENC()`（`application-prod.yml` 推荐，密文可入库）

```yaml
# src/main/resources/application-prod.yml
file:
  storage: ${FILE_STORAGE:oss}
  oss:
    endpoint: ${OSS_ENDPOINT:oss-cn-hangzhou.aliyuncs.com}
    bucket: ${OSS_BUCKET:stu-manager}
    access-key-id: ENC(R9kZ3xQ......==)      # 密文，进仓库无所谓
    access-key-secret: ENC(2pLs8V......==)
    url-prefix: ${OSS_URL_PREFIX:}
```

生成密文（密钥仍是环境变量 `JASYPT_ENCRYPTOR_PASSWORD`，跟 `DB_PASSWORD` 同一套路，**别把它也写进 yml**）：

```java
// 临时跑一次即可（贴到任意测试里，跑完删掉）
@Autowired StringEncryptor encryptor;          // com.ulisesbocchio.jasyptspringboot.encryptor 链路的 Bean
System.out.println("ENC(" + encryptor.encrypt("LTAI5t******") + ")");
```

命令行方式（等价，注意本项目算法是 `PBEWITHHMACSHA512ANDAES_256` + 随机 IV）：

```powershell
java -cp .\jasypt-1.9.3.jar org.jasypt.intf.cli.JasyptPBEStringEncryptionCLI `
  input="LTAI5t******" password="$env:JASYPT_ENCRYPTOR_PASSWORD" `
  algorithm="PBEWITHHMACSHA512ANDAES_256" ivGeneratorClassName="org.jasypt.iv.RandomIvGenerator"
```

解密失败排查顺序：`JASYPT_ENCRYPTOR_PASSWORD` 是否与加密时一致 → algorithm 是否一致 → iv-generator 是否 `RandomIvGenerator`。

### 3）阿里云 RAM 角色（ECS 实例 RAM 角色，最安全）

ECS 绑角色后 SDK 用 `CredentialsProviderFactory.newECSMetadataServiceCredentialsFetcher()` 取临时凭证，机器上不留 AK。
生产可上，教学项目不作要求。

---

## 六、本地模式说明

- 目录结构：`./uploads/2026/09/<32位uuid>.jpg`（按年月分桶，别把十万个文件堆在一个目录）。
- 回显链路：`GET /api-dev/file/view/2026/09/xxx.jpg` → `FileService.load()` → 读字节 → 按扩展名给 `Content-Type` → `Content-Disposition: inline`（图片/pdf 浏览器直接预览）。
- **必须防路径穿越**：`load()` 里两道——
  1. 粗筛：含 `..`、`\`、NUL、绝对路径的直接 403；
  2. 真防线：`root.resolve(输入).normalize()` 之后 `startsWith(root)` 必须成立，否则 403。
     注：`/file/view/../../application.yml` 这种明文穿越通常先被 Tomcat 的 URI 归一化拦成 400；
     业务层这两道是给"能走到 Service 的编码变体"（`%2e%2e%2f` 之类，取决于容器配置）兜底的，两层都要在。
- `uploads/` 记得加进 `.gitignore`（本课没改它，落地时补一行）。
- 上线用 OSS 前，本地目录里的历史文件要手工 `ossutil cp -r` 迁桶（或者干脆开发/演示数据不迁）。

---

## 七、接口与 curl 自测

| 接口 | 权限 | 说明 |
|---|---|---|
| `POST /api-dev/file/upload` | 需登录（`@SaCheckLogin`） | multipart 字段名固定 `file`；带 `@OperationLog`，会落 `sys_oper_log` |
| `GET /api-dev/file/view/{stored}` | 需登录 | 仅 local 模式；`stored` 是 `2026/09/xxx.jpg` 这一段 |

```bash
# 1) 登录拿 Cookie（Sa-Token Cookie 模式：-c/-b 同一个 cookie jar）
curl -s -c /tmp/ck.txt -X POST http://localhost:8080/api-dev/auth/login \
     -H 'Content-Type: application/json' -d '{"username":"admin","password":"123456"}'

# 2) 上传（-F 就是 multipart/form-data，字段名 file）
curl -s -b /tmp/ck.txt -F "file=@/tmp/demo.png" http://localhost:8080/api-dev/file/upload
# → {"code":200,"msg":"操作成功","data":{"url":"/api-dev/file/view/2026/09/3f1c....png","name":"demo.png","size":20480}}

# 3) 回显（local 模式）：-o 落文件，看状态码与 Content-Type
curl -s -b /tmp/ck.txt -o /tmp/back.png -w '%{http_code} %{content_type}\n' \
     "http://localhost:8080$(上一步返回的 url)"

# 4) 越界必须被拒（防路径穿越的回归用例）
curl -s -b /tmp/ck.txt "http://localhost:8080/api-dev/file/view/../../application.yml" -w '\n%{http_code}\n'
#   → 400：Tomcat 在解码/归一化 URI 阶段就拦掉了带 .. 的路径（第一道防线，压根进不到 Controller）
curl -s -b /tmp/ck.txt --path-as-is "http://localhost:8080/api-dev/file/view/2026/09/..%2F..%2Fapplication.yml" -w '\n%{http_code}\n'
#   → 400（容器拦）或 403（业务层 normalize+startsWith 拦）——两种都算通过，关键是不能把文件内容吐出去

# 5) 非白名单类型必须 400
cp pom.xml /tmp/evil.exe && curl -s -b /tmp/ck.txt -F "file=@/tmp/evil.exe" http://localhost:8080/api-dev/file/upload

# 6) oss 模式冒烟：容器启动带 FILE_STORAGE=oss + 四项 oss 配置，重复第 2 步，
#    返回的应是 https://bucket.oss-cn-hangzhou.aliyuncs.com/2026/09/xxx.png（或自定义域名），浏览器能直接打开
```

---

## 八、前端接入示例（**下一课再落到业务页面**）

`el-upload` 的写法（Cookie 模式关键三件事：`with-credentials`、字段名 `file`、自己接管成功判断——
它拿到的是统一返回体 `{code,msg,data}`，不是裸数据，`code!=200` 也算 HTTP 200）：

```vue
<el-upload
  class="uploader"
  action="/api-dev/file/upload"
  name="file"
  :show-file-list="false"
  :with-credentials="true"
  :before-upload="beforeUpload"
  :on-success="onSuccess"
  :on-error="onError">
  <el-button type="primary">选择文件</el-button>
</el-upload>

<script setup>
import { ElMessage } from 'element-plus'
// 白名单与后端保持一致（后端才是权威，前端只是提前挡一下提升体验）
const EXT = ['jpg','jpeg','png','gif','pdf','doc','docx','xls','xlsx','zip']
function beforeUpload(f) {
  const ext = f.name.split('.').pop()?.toLowerCase()
  if (!EXT.includes(ext)) { ElMessage.error('仅支持：' + EXT.join('/')); return false }
  if (f.size > 10 * 1024 * 1024) { ElMessage.error('文件不能超过 10MB'); return false }
  return true                      // false 之外抛错也能中断上传
}
function onSuccess(res, file) {
  if (res.code !== 200) { ElMessage.error(res.msg || '上传失败'); return }   // 统一返回体要自己判
  form.avatar = res.data.url       // 存进业务字段的就是这个 url（oss 模式是公网绝对地址）
  ElMessage.success('上传成功')
}
function onError() { ElMessage.error('上传失败，请重试') }
</script>
```

要点：
- 生产打包 `action` 要写 `/api/file/upload`（context-path 随环境变），跟 `api/http.js` 一样用
  `import.meta.env.VITE_API_BASE_URL || '/api-dev'` 拼，别把 `/api-dev` 写死在模板里。
- 回显 `<img :src="url">`：相对地址时同源、Cookie 自动带上（local 模式能出图）；
  OSS 公共读桶给的是绝对公网地址，不经后端、不带 Cookie，任何页面都能显示。
- 后端校验的是**扩展名**，不校验文件真实头（magic number）。真要做严谨，下一课补 `Files.probeContentType`/图片重编码。

---

## 九、FAQ / 踩坑预警

| 现象 | 原因与处理 |
|---|---|
| 启动即失败：`file.storage=oss，但 file.oss 的 ... 未配置齐全` | `OssClientConfig` 快速失败。四项（endpoint/bucket/AK/Secret）都得有值——宁可启动炸，也别等用户上传时 500 |
| 本地跑得好，`storage=oss` 一开就找不到 OSS Bean | `@ConditionalOnProperty(prefix="file", name="storage", havingValue="oss")`：`local` 模式下**故意不创建**该 Bean（没 AK 的开发机才不会炸） |
| `AccessDenied` / 上传 403 | RAM 用户没授权（`oss:PutObject`），或桶开了"阻止公共访问"导致写策略被覆盖；核对桶名与 key 前缀 |
| `SignatureDoesNotMatch` / 提示签名版本不支持 | 新建 Bucket 不支持 V1 签名。本项目按 endpoint 反推 region 走 V4（`oss-cn-hangzhou[-internal].aliyuncs.com` → `cn-hangzhou`）；**endpoint 请用标准域名**，把自定义域名填到 `url-prefix` 而不是 `endpoint` |
| `NoClassDefFoundError: javax/xml/bind/...`（跑起来才炸，编译不报错） | JAXB 在 JDK 9+ 被移出标准库。把 `pom.xml` 里注释着的 `jaxb-api:2.3.1` + `javax.activation:activation:1.1.1` 两段取消注释（官方文档的第三件 `org.glassfish.jaxb:jaxb-runtime:2.3.3` 有意没写进来：它拉的是 `jakarta.xml.bind-api:2.3.x`，会被 Boot 4 的依赖管理抬到 4.x，属包命名空间撞车高风险；只补前两件通常就够 SDK 抛得出友好异常而不是 NoClassDefFoundError） |
| 上传大文件报 500（而不是友好提示） | 请求在进 Controller 前就被 `spring.servlet.multipart.max-file-size` 拦下；`GlobalExceptionHandler` 目前**没有** `MaxUploadSizeExceededException` 分支，会走 500 兜底。想给用户友好文案，需要给全局异常处理器补一个分支（属 common 包，本课未动） |
| 图片上传成功但页面上显示不出来（侧边栏/详情页空白） | 桶是私有读 → 公网 URL 403。改公共读，或下一课做预签名 URL |
| 没带 `file` 字段就 POST → 500 | 缺 part 抛的是 `MissingServletRequestPartException`，`GlobalExceptionHandler` 没有它（也没有上一条的 `MaxUploadSizeExceededException`）的分支，会走 500 兜底。属 common 包，本课按约定未动，要友好文案请一并补两个分支 |
| 想清空某角色的全部菜单权限 | 做不到，而且是故意的：`assignMenus` 空集合直接拒绝（防误清空），`menuIds` 传空 = 不改动。真要清空需要单独设计（例如显式 `confirmClear` 标志） |

---

## 十、参考链接

- OSS Java SDK V1（安装/凭证/客户端配置/内网域名/签名版本）：<https://help.aliyun.com/zh/oss/developer-reference/oss-java-sdk>
- 上传文件（Java SDK V1，putObject 示例）：<https://www.alibabacloud.com/help/zh/oss/developer-reference/upload-objects-8>
- 地域与 Endpoint 对照：<https://help.aliyun.com/zh/oss/user-guide/regions-and-endpoints>
- SDK 版本清单（Maven Central 元数据）：<https://repo1.maven.org/maven2/com/aliyun/oss/aliyun-sdk-oss/maven-metadata.xml>
- SDK 源码与示例：<https://github.com/aliyun/aliyun-oss-java-sdk>
- RAM 权限策略示例：<https://help.aliyun.com/zh/oss/common-examples-of-ram-policies>
- jasypt-spring-boot：<https://github.com/ulisesbocchio/jasypt-spring-boot>
