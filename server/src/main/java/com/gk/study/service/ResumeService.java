package com.gk.study.service;


import com.gk.study.entity.Resume;
import com.gk.study.entity.ResumeSection;
import com.gk.study.entity.ResumeAttachment;

import java.util.List;

public interface ResumeService {
    List<Resume> getResumeList();
    void createResume(Resume resume);
    void deleteResume(String id);

    void updateResume(Resume resume);

    Resume getDetail(String userId);

    /**
     * 按简历 ID 查询简历（含工作/项目/教育经历段落）。
     * 供 HR 在投递管理里查看投递者在线简历使用。
     */
    Resume getByIdWithSections(String resumeId);

    /** 查询一份简历的经历段落，按 sort_no 升序 */
    List<ResumeSection> getSections(String resumeId);

    /** 整体覆盖保存经历段落（先按 resume_id 删除，再逐条插入） */
    void saveSections(String resumeId, List<ResumeSection> sections);

    /** List attachments for a resume, including a legacy raw value when present. */
    List<ResumeAttachment> getAttachments(String resumeId, String legacyRaw);

    /** Save new attachment rows after files have been stored. */
    void saveAttachments(String resumeId, List<ResumeAttachment> attachments);

    /** Delete one attachment after a resume-owner permission check. */
    void deleteAttachment(String attachmentId, String resumeId);

    ResumeAttachment getAttachment(String attachmentId, String resumeId);
}
