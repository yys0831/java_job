package com.gk.study.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gk.study.entity.QuickReply;

import java.util.List;

public interface QuickReplyService extends IService<QuickReply> {

    List<QuickReply> listByUser(String userId);

    int countByUser(String userId);

    /** 仅允许删除自己的常用语 */
    boolean removeByIdAndUser(String id, String userId);
}
