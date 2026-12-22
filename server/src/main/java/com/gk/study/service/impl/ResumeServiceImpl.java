package com.gk.study.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gk.study.entity.Resume;
import com.gk.study.entity.ResumeSection;
import com.gk.study.entity.ResumeAttachment;
import com.gk.study.mapper.ResumeMapper;
import com.gk.study.mapper.ResumeSectionMapper;
import com.gk.study.mapper.ResumeAttachmentMapper;
import com.gk.study.service.ResumeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 简历服务实现。
 *
 * <p>日志集中在"写操作"上：新建/更新/删除简历、覆盖保存经历段落。
 * 简历是投递的前置数据，出现"投递不了"时往往要回头确认"简历到底建没建、段落存没存进去"，
 * 这几条日志就是用来回答这个问题的。</p>
 */
@Service
public class ResumeServiceImpl extends ServiceImpl<ResumeMapper, Resume> implements ResumeService {

    private static final Logger logger = LoggerFactory.getLogger(ResumeServiceImpl.class);

    @Autowired
    ResumeMapper mapper;

    @Autowired
    ResumeSectionMapper sectionMapper;

    @Autowired
    ResumeAttachmentMapper attachmentMapper;

    @Override
    public List<Resume> getResumeList() {
        return mapper.selectList(new QueryWrapper<>());
    }

    @Override
    public void createResume(Resume resume) {
        mapper.insert(resume);
        logger.info("新建简历 resumeId={} userId={} name={}",
                resume.getId(), resume.getUserId(), resume.getName());
    }

    @Override
    public void deleteResume(String id) {
        mapper.deleteById(id);
        // 级联删除经历段落，避免残留孤儿数据
        QueryWrapper<ResumeSection> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("resume_id", id);
        int removed = sectionMapper.delete(queryWrapper);
        QueryWrapper<ResumeAttachment> attachmentQuery = new QueryWrapper<>();
        attachmentQuery.eq("resume_id", id);
        attachmentMapper.delete(attachmentQuery);
        logger.info("删除简历 resumeId={}（同时清理经历段落 {} 条）", id, removed);
    }

    @Override
    public void updateResume(Resume resume) {
        mapper.updateById(resume);
        logger.info("更新简历 resumeId={} userId={} name={}",
                resume.getId(), resume.getUserId(), resume.getName());
    }

    @Override
    public Resume getDetail(String userId) {
        QueryWrapper<Resume> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("user_id", userId).orderByDesc("id").last("limit 1");
        Resume resume = mapper.selectOne(queryWrapper);
        if (resume == null) {
            // 用户还没有简历是常见情况（首次投递前必须先去填），用 debug 级别
            logger.debug("用户 {} 尚未创建简历", userId);
            return null;
        }
        fillSections(resume);
        resume.setAttachments(getAttachments(String.valueOf(resume.getId()), resume.getRaw()));
        return resume;
    }

    @Override
    public Resume getByIdWithSections(String resumeId) {
        if (StringUtils.isEmpty(resumeId)) {
            return null;
        }
        Resume resume = mapper.selectById(resumeId);
        fillSections(resume);
        if (resume != null) {
            resume.setAttachments(getAttachments(String.valueOf(resume.getId()), resume.getRaw()));
        }
        return resume;
    }

    @Override
    public List<ResumeSection> getSections(String resumeId) {
        if (StringUtils.isEmpty(resumeId)) {
            return new ArrayList<>();
        }
        QueryWrapper<ResumeSection> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("resume_id", resumeId).orderByAsc("sort_no", "id");
        return sectionMapper.selectList(queryWrapper);
    }

    @Override
    public void saveSections(String resumeId, List<ResumeSection> sections) {
        if (StringUtils.isEmpty(resumeId)) {
            logger.warn("保存经历段落被跳过：resumeId 为空");
            return;
        }
        // 整体覆盖：先清空该简历的旧段落。前端每次提交的就是完整列表，
        // 逐条 diff 的复杂度换不来实际收益，先删后插最简单也最不容易出错。
        QueryWrapper<ResumeSection> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("resume_id", resumeId);
        int removed = sectionMapper.delete(queryWrapper);

        if (sections == null || sections.isEmpty()) {
            logger.info("简历 {} 的经历段落已清空（原 {} 条）", resumeId, removed);
            return;
        }
        int index = 0;
        int skipped = 0;
        for (ResumeSection section : sections) {
            // 标题为空视为"点了添加却没填"，跳过，避免脏数据落库
            if (section == null || StringUtils.isEmpty(section.getTitle())) {
                skipped++;
                continue;
            }
            section.setId(null);            // 主键交由数据库自增分配
            section.setResumeId(resumeId);
            if (section.getSortNo() == null) {
                section.setSortNo(index);
            }
            index++;
            sectionMapper.insert(section);
        }
        // 把"提交了几条、实际写入几条、跳过几条"都记下来：
        // 前端显示"保存成功"但内容对不上时，这条日志能立刻定位是解析问题还是过滤问题
        logger.info("简历 {} 保存经历段落：写入 {} 条，跳过空标题 {} 条（原 {} 条已覆盖）",
                resumeId, index, skipped, removed);
    }

    @Override
    public List<ResumeAttachment> getAttachments(String resumeId, String legacyRaw) {
        QueryWrapper<ResumeAttachment> query = new QueryWrapper<>();
        query.eq("resume_id", resumeId).orderByAsc("sort_no", "id");
        List<ResumeAttachment> attachments = attachmentMapper.selectList(query);
        if (attachments == null) {
            attachments = new ArrayList<>();
        }
        // Keep old single-file resumes readable even before the optional migration
        // has copied b_resume.raw into the new attachment table.
        boolean legacyAlreadyMigrated = !StringUtils.isEmpty(legacyRaw) && attachments.stream()
                .anyMatch(item -> legacyRaw.equals(item.getStoredName()));
        if (!StringUtils.isEmpty(legacyRaw) && !legacyAlreadyMigrated) {
            ResumeAttachment legacy = new ResumeAttachment();
            legacy.setId(0L);
            legacy.setResumeId(Long.valueOf(resumeId));
            legacy.setStoredName(legacyRaw);
            legacy.setOriginalName(legacyRaw);
            legacy.setSortNo(-1);
            attachments.add(0, legacy);
        }
        return attachments;
    }

    @Override
    public void saveAttachments(String resumeId, List<ResumeAttachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return;
        }
        for (ResumeAttachment attachment : attachments) {
            attachment.setId(null);
            attachment.setResumeId(Long.valueOf(resumeId));
            attachmentMapper.insert(attachment);
        }
    }

    @Override
    public void deleteAttachment(String attachmentId, String resumeId) {
        QueryWrapper<ResumeAttachment> query = new QueryWrapper<>();
        query.eq("id", attachmentId).eq("resume_id", resumeId);
        attachmentMapper.delete(query);
    }

    @Override
    public ResumeAttachment getAttachment(String attachmentId, String resumeId) {
        QueryWrapper<ResumeAttachment> query = new QueryWrapper<>();
        query.eq("id", attachmentId).eq("resume_id", resumeId);
        return attachmentMapper.selectOne(query);
    }

    /** 给简历装配经历段落；简历为空时直接返回，前端无需判空 */
    private void fillSections(Resume resume) {
        if (resume == null) {
            return;
        }
        resume.setSections(getSections(String.valueOf(resume.getId())));
    }
}
