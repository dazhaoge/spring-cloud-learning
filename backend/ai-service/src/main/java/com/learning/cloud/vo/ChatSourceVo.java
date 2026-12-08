package com.learning.cloud.vo;

/** 持久化在回答上的 RAG 引用，供历史会话重新展示来源。 */
public record ChatSourceVo(String title, String content, String url, double score) {}
