package edu.ucsb.cs156.happiercows.controllers;

import edu.ucsb.cs156.happiercows.errors.ConsentBriefingChangedException;
import edu.ucsb.cs156.happiercows.errors.ConsentBriefingRefusedException;
import edu.ucsb.cs156.happiercows.errors.ConsentDecisionRefusedException;
import edu.ucsb.cs156.happiercows.errors.ConsentDecisionRequiredException;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.InvalidNumberOfCowsException;
import edu.ucsb.cs156.happiercows.errors.NoCowsException;
import edu.ucsb.cs156.happiercows.errors.NotEnoughMoneyException;
import edu.ucsb.cs156.happiercows.errors.GameHiddenException;
import edu.ucsb.cs156.happiercows.errors.InvalidPageRequestException;
import edu.ucsb.cs156.happiercows.errors.ResearchDataRefusedException;
import edu.ucsb.cs156.happiercows.errors.CourseAccessDeniedException;
import edu.ucsb.cs156.happiercows.errors.CourseManagementDeniedException;
import edu.ucsb.cs156.happiercows.errors.GameCourseOwnerMismatchException;
import edu.ucsb.cs156.happiercows.errors.GameManagementDeniedException;
import edu.ucsb.cs156.happiercows.errors.GameOwnerChangeDeniedException;
import edu.ucsb.cs156.happiercows.errors.GameOwnerChoiceDeniedException;
import edu.ucsb.cs156.happiercows.errors.GameOwnerRefusedException;
import edu.ucsb.cs156.happiercows.errors.JobAccessDeniedException;
import edu.ucsb.cs156.happiercows.errors.NotEnrolledInCourseAssociatedWithGameException;
import org.springframework.beans.factory.annotation.Autowired;

import edu.ucsb.cs156.happiercows.models.CurrentUser;
import edu.ucsb.cs156.happiercows.services.CurrentUserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.Map;

public abstract class ApiController {
  @Autowired
  private CurrentUserService currentUserService;

  protected CurrentUser getCurrentUser() {
    return currentUserService.getCurrentUser();
  }
  
  protected Object genericMessage(String message) {
    return Map.of("message", message);
  }

  @ExceptionHandler({ EntityNotFoundException.class })
  @ResponseStatus(HttpStatus.NOT_FOUND)
  public Object handleGenericException(Throwable e) {
    return Map.of(
      "type", e.getClass().getSimpleName(),
      "message", e.getMessage()
    );
  }

  @ExceptionHandler({ NoCowsException.class, NotEnoughMoneyException.class, InvalidNumberOfCowsException.class, GameHiddenException.class, CourseAccessDeniedException.class, GameCourseOwnerMismatchException.class, GameOwnerChangeDeniedException.class, GameOwnerRefusedException.class, ConsentBriefingRefusedException.class, ConsentDecisionRefusedException.class, ConsentDecisionRequiredException.class, InvalidPageRequestException.class, ResearchDataRefusedException.class})
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  public Object handleBadRequest(Throwable e) {
    return Map.of(
      "type", e.getClass().getSimpleName(),
      "message", e.getMessage()
    );
  }

  @ExceptionHandler({ ConsentBriefingChangedException.class })
  @ResponseStatus(HttpStatus.CONFLICT)
  public Object handleConflict(Throwable e) {
    return Map.of(
      "type", e.getClass().getSimpleName(),
      "message", e.getMessage()
    );
  }

  @ExceptionHandler({ NotEnrolledInCourseAssociatedWithGameException.class, CourseManagementDeniedException.class, GameManagementDeniedException.class, GameOwnerChoiceDeniedException.class, JobAccessDeniedException.class })
  @ResponseStatus(HttpStatus.FORBIDDEN)
  public Object handleForbidden(Throwable e) {
    return Map.of(
      "type", e.getClass().getSimpleName(),
      "message", e.getMessage()
    );
  }
}
