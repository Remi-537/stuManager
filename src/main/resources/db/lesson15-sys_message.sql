-- 第 12 课：站内消息 sys_message（通用能力，审批结果/预警通知的载体）
-- 设计要点：
-- ① 一条消息 = 一个接收人 + 标题 + 内容 + 已读标记，只 insert + 改已读，不 update 内容不 delete（留痕）；
-- ② is_read 由接收人自己触发（标为已读/全部已读），配合 (user_id, is_read) 索引秒查未读数；
-- ③ 消息写入与业务同事务（如审批通过 + 通知学生），业务回滚则消息也不落库——不产生"假通知"。
CREATE TABLE IF NOT EXISTS sys_message (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT       NOT NULL                COMMENT '接收人ID（→sys_user.id）',
    title       VARCHAR(100) NOT NULL                COMMENT '标题',
    content     VARCHAR(500) DEFAULT NULL            COMMENT '内容',
    is_read     TINYINT      NOT NULL DEFAULT 0      COMMENT '是否已读：0未读 1已读',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_user_read (user_id, is_read)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内消息表';
