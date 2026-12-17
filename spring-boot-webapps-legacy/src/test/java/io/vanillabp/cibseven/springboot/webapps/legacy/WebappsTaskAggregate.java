package io.vanillabp.cibseven.springboot.webapps.legacy;

import io.vanillabp.spi.service.NoSyncWithBPMS;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The workflow aggregate of the process whose user task a web application completes.
 */
@Entity
@Table(name = "WEBAPPS_TASK_AGGREGATE")
public class WebappsTaskAggregate {

  @Id
  private String id;

  /** The id of the user task, set when VanillaBP is told about the task. */
  @NoSyncWithBPMS
  private String reviewTaskId;

  /** Set by the service task after the user task, so only after the completion. */
  @NoSyncWithBPMS
  private boolean archived;

  public String getId() {
    return id;
  }

  public void setId(
      final String id) {
    this.id = id;
  }

  public String getReviewTaskId() {
    return reviewTaskId;
  }

  public void setReviewTaskId(
      final String reviewTaskId) {
    this.reviewTaskId = reviewTaskId;
  }

  public boolean isArchived() {
    return archived;
  }

  public void setArchived(
      final boolean archived) {
    this.archived = archived;
  }

}
