package vn.edu.hust.dmhust.modules.notification.application.notice;

/** Where an opened notice points; the record is read through its owner's endpoint. */
public record NoticeTarget(String recordType, String recordRef) {}
