package com.jobagent.ai;

/** Un tour de conversation : role "user" ou "assistant". */
public record ChatTurn(String role, String content) {}
