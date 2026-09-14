# media 模块 —— 学院宣传统计（第 48 课重构）

> 旧版"学生社交媒体账号登记"（media_info + MediaPlatform/MediaStatus 枚举）已整体下线，
> 旧表与旧类全部删除，无跨模块引用残留。新业务：登记学院对外宣传发布的文章/视频，
> 记录阅读/点赞/在看/评论/考核分值，支持按平台、级别统计。

## 一、设计要点

| 决策 | 理由 |
|---|---|
| 平台 = 字典表 `media_platform`，**禁止枚举硬编码** | 发布渠道（外媒、学校网站、微信原创、抖音、视频号、云尚信息原创推文…）由业务随时增减——"会变的数据进表，不变的规则进代码" |
| 级别 = `VARCHAR(20)` 自由存储 | 国家级/省级/市级/校级暂稳定；需要动态化时再升字典，不提前建表过度设计 |
| 作品行冗余 `platform_name` 快照 | 字典改名/删除不能篡改历史登记的统计口径（服务端按 platformId 推导写入，前端传了也不算数） |
| 作品行 `college_id` = 登记人学院 | 宣传作品是院级资产；数据范围：admin 全量、书记/院长/辅导员=本院（第 43 课院级收口口径，作品无班级维度） |

## 二、文件清单

- `entity/`：`MediaPlatform`（平台字典）、`MediaArticle`（宣传作品）
- `dto/`：`MediaPlatform{Create,Update,Query}`、`MediaArticle{Create,Update,Query}`（Update 全字段可空=null 不修改）
- `vo/`：`MediaArticleVO`（+platformName/collegeName/creatorName 联表列）
- `mapper/` + `resources/mapper/media/`：手写 XML，count 与列表共用 `<sql id="articleWhere">` 保口径对称
- `service/`：`MediaPlatformService`（名称唯一校验、引用保护删除）、`MediaArticleService`（平台快照、学院范围、统计）
- `controller/`：`MediaPlatformController`（/media/platform）、`MediaArticleController`（/media/article）

## 三、权限点与角色矩阵（sys_menu 104/106/107/108 + 112~115，lesson48）

| perms | admin | dean/secretary | counselor | student |
|---|---|---|---|---|
| media:article:list（分页/详情/统计） | ● | ●本院 | ●本院 | — |
| media:article:add | ● | ● | ● | — |
| media:article:edit / delete | ● | ● | — | — |
| media:platform:list | ● | ● | ● | — |
| media:platform:add / edit / delete | ● | ● | — | — |

## 四、统计口径

`GET /media/article/statistics` → `{byPlatform:[{platformId,platformName,articleCount,readTotal,likeTotal,scoreTotal}], byLevel:[{level,articleCount,readTotal,scoreTotal}]}`
GROUP BY 落在作品行的 **platform_id + platform_name 快照**上：同 id 不同名（历史改名）按快照拆行，如实反映"当时发在哪个平台"。level 空/NULL 归入"未标注"。

## 五、坑位备忘

1. 平台软删前先查 `countArticlesByPlatformId`——有引用就 400 引导"改停用"，防统计出现字典外的幽灵平台；
2. 数值计数"清零要显式传 0"，Update 的 null=保持原值（Create 才是 null→0）；
3. 跨院访问详情/编辑/删除一律 404 同文案（防探测），不存在 403"无权限"这种自曝提示。
