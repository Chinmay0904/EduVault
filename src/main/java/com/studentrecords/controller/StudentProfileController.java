package com.studentrecords.controller;

import com.studentrecords.dao.StudentDao;
import com.studentrecords.dao.UserDao;
import com.studentrecords.exception.StudentNotFoundException;
import com.studentrecords.model.AppUser;
import com.studentrecords.model.Student;
import com.studentrecords.service.QuizService;
import com.studentrecords.service.AcademicService;
import com.studentrecords.service.AttendanceService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Locale;

/** Student portal: a signed-in student can see and maintain their own record. */
@Controller
@RequestMapping("/profile")
public class StudentProfileController {

    private static final int MAX_PHONE_LENGTH = 20;

    private final UserDao userDao;
    private final StudentDao studentDao;
    private final QuizService quizService;

    private final AttendanceService attendance;

    private final AcademicService academic;

    public StudentProfileController(UserDao userDao, StudentDao studentDao, QuizService quizService, AttendanceService attendance, AcademicService academic) {
        this.academic = academic;
        this.attendance = attendance;
        this.userDao = userDao;
        this.studentDao = studentDao;
        this.quizService = quizService;
    }

    @GetMapping
    public String profile(Authentication authentication, Model model) {
        AppUser account = currentAccount(authentication);
        Student student = linkedStudent(account);
        model.addAttribute("account", account);
        if (student == null) {
            model.addAttribute("att", attendance.authored(account.getId()));
            return "account/profile";
        }
        var courses = academic.options(student.getDepartmentId());
        model.addAttribute("courses", courses);
        model.addAttribute("maxSemester", courses.stream().mapToInt(p -> p.getSemesterLimit()).max().orElse(1));
        model.addAttribute("att", attendance.overall(student.getId()));
        model.addAttribute("student", student);
        model.addAttribute("performance", quizService.performance(student.getId()));
        model.addAttribute("attempts", quizService.attemptsForStudent(student.getId()));
        return "student/profile";
    }

    @PostMapping("/contact")
    public String updateContact(@RequestParam(required = false) String phone,
                                @RequestParam(required = false) String addressLine1,
                                @RequestParam(required = false) String city,
                                @RequestParam(required = false) String state,
                                @RequestParam(required = false) String postalCode,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        AppUser account = currentAccount(authentication);
        Student student = linkedStudent(account);
        if (student == null) {
            return "redirect:/dashboard";
        }

        String trimmedPhone = trim(phone);
        if (trimmedPhone == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "A phone number is required.");
            return "redirect:/profile";
        }
        if (trimmedPhone.length() > MAX_PHONE_LENGTH) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Phone number must be at most " + MAX_PHONE_LENGTH + " characters.");
            return "redirect:/profile";
        }

        if (!trimmedPhone.matches("^\\+?[0-9][0-9 ()-]{6,19}$")
                || (postalCode != null && !postalCode.trim().matches("^$|^[A-Za-z0-9 -]{3,12}$"))
                || (addressLine1 != null && addressLine1.length() > 160)
                || (city != null && city.length() > 80) || (state != null && state.length() > 80)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Check the phone, address and postal code.");
            return "redirect:/profile";
        }

        studentDao.updateContactDetails(student.getId(), trimmedPhone,
                trim(addressLine1), trim(city), trim(state), trim(postalCode));
        redirectAttributes.addFlashAttribute("successMessage", "Your contact details were updated.");
        return "redirect:/profile";
    }

    private AppUser currentAccount(Authentication authentication) {
        return userDao.findByEmail(authentication.getName())
                .orElseThrow(() -> new StudentNotFoundException(-1));
    }

    private Student linkedStudent(AppUser account) {
        if (account.getStudentId() == null) {
            return null;
        }
        return studentDao.findById(account.getStudentId())
                .orElseThrow(() -> new StudentNotFoundException(account.getStudentId()));
    }

    private static String trim(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
