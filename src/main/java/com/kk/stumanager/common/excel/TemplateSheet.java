package com.kk.stumanager.common.excel;

import java.util.List;

/**
 * 一个待写出的 Sheet 描述。
 *
 * @param name Sheet 名称
 * @param head 行模型（决定表头）
 * @param rows 数据行；可为空列表，仅写表头
 */
public record TemplateSheet(String name, Class<?> head, List<?> rows) {
}
