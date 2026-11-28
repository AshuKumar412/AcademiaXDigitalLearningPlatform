package soa.enrollmentservice.dto;

import java.util.List;

public class CartMergeRequest {
    private List<Long> courseIds;

    public List<Long> getCourseIds() { return courseIds; }
    public void setCourseIds(List<Long> courseIds) { this.courseIds = courseIds; }
}
