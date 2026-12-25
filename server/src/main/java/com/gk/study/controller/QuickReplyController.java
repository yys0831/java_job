package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.QuickReply;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.service.QuickReplyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 聊天常用语：登录用户维护自己的快捷话术。
 */
@RestController
@RequestMapping("/quickReply")
public class QuickReplyController {

    private static final int MAX_REPLY_COUNT = 20;
    private static final int MAX_CONTENT_LENGTH = 200;

    @Autowired
    QuickReplyService service;

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/list", method = RequestMethod.GET)
    public APIResponse list() {
        List<QuickReply> list = service.listByUser(AuthContext.userId());
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/create", method = RequestMethod.POST)
    public APIResponse create(String content) {
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) {
            return new APIResponse(ResponeCode.FAIL, "请输入常用语内容");
        }
        if (text.length() > MAX_CONTENT_LENGTH) {
            return new APIResponse(ResponeCode.FAIL, "常用语最多 200 字");
        }
        String userId = AuthContext.userId();
        if (service.countByUser(userId) >= MAX_REPLY_COUNT) {
            return new APIResponse(ResponeCode.FAIL, "常用语最多保存 20 条");
        }
        QuickReply reply = new QuickReply();
        reply.setUserId(userId);
        reply.setContent(text);
        reply.setSortOrder(0);
        reply.setCreateTime(String.valueOf(System.currentTimeMillis()));
        service.save(reply);
        return new APIResponse(ResponeCode.SUCCESS, "添加成功", reply);
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/delete", method = RequestMethod.POST)
    public APIResponse delete(String id) {
        if (id == null || id.trim().isEmpty()) {
            return new APIResponse(ResponeCode.FAIL, "缺少常用语ID");
        }
        boolean removed = service.removeByIdAndUser(id.trim(), AuthContext.userId());
        if (!removed) {
            return new APIResponse(ResponeCode.FAIL, "常用语不存在");
        }
        return new APIResponse(ResponeCode.SUCCESS, "删除成功");
    }
}
