package com.studentrecords.service;

import com.studentrecords.dao.*;
import com.studentrecords.dto.*;
import com.studentrecords.dto.ImportPreview.*;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.model.*;
import jakarta.validation.Validator;
import org.apache.commons.csv.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
public class StudentImportService {
    private static final int BATCH = 250;
    private final Validator validator;
    private final StudentDao students;
    private final ProgramDao programs;
    private final int maxRows;
    private final int maxMb;

    public StudentImportService(Validator validator, StudentDao students, ProgramDao programs,
            @Value("${app.import-max-rows}") int maxRows, @Value("${IMPORT_MAX_MB:5}") int maxMb) {
        this.validator = validator;
        this.students = students;
        this.programs = programs;
        this.maxRows = maxRows;
        this.maxMb = maxMb;
    }

    public int maxRows() { return maxRows; }
    public int maxMb() { return maxMb; }

    public void checkFile(String name, long size) {
        if (name==null || !name.toLowerCase(Locale.ROOT).endsWith(".csv")) throw error("File","Select a .csv file.");
        if (size==0 || size>maxMb*1024L*1024) throw error("File","Select a nonempty CSV up to "+maxMb+" MB.");
    }

    private record Input(long number, List<String> cells) {
        String value(int index) { return cells.get(index); }
        String email() { return value(3).toLowerCase(Locale.ROOT); }
        String reg() { return value(0); }
    }

    private static BusinessValidationException error(String field,String message) {
        return new BusinessValidationException(field,message);
    }

    private List<Input> parse(byte[] data) {
        checkFile("upload.csv",data.length);
        var format = CSVFormat.RFC4180.builder().setIgnoreEmptyLines(true).setIgnoreSurroundingSpaces(true).get();
        try (var reader = new InputStreamReader(new ByteArrayInputStream(data), StandardCharsets.UTF_8.newDecoder());
             var source = new PushbackReader(reader)) {
            int first = source.read();
            if (first!=-1 && first!=0xfeff) source.unread(first);
            try (var csv = format.parse(source)) {
                var it = csv.iterator();
                if (!it.hasNext()) throw error("Header","Missing header row.");
                List<String> header = it.next().stream().map(String::strip).toList();
                List<String> schema = Arrays.asList(CsvExportService.HEADERS);
                if (header.size()!=schema.size() || !header.containsAll(schema)) {
                    throw error("Header","Use each of the 18 template columns exactly once. Check missing, repeated or extra headings.");
                }
                int[] order = schema.stream().mapToInt(header::indexOf).toArray();
                var result = new ArrayList<Input>();
                while (it.hasNext()) {
                    var row = it.next();
                    if (row.size()==1 && row.get(0).isBlank()) continue;
                    if (result.size()>=maxRows) throw error("File","The limit is "+maxRows+" records.");
                    List<String> cells = row.size()!=order.length ? List.of() :
                            Arrays.stream(order).mapToObj(i -> unescape(row.get(i).strip())).toList();
                    result.add(new Input(row.getRecordNumber(),cells));
                }
                if (result.isEmpty()) throw error("File","Add at least one student below the headings.");
                return result;
            }
        } catch (IOException | UncheckedIOException ex) {
            throw error("File","Check CSV quoting and save the file in UTF-8.");
        }
    }

    // CsvWriter adds this prefix to spreadsheet-sensitive values, including international phones.
    private static String unescape(String s) {
        if (s.indexOf(0)>=0) throw error("File","Remove binary data from the CSV.");
        return s.length()>1 && s.charAt(0)==39 && "=+-@".indexOf(s.charAt(1))>=0 ? s.substring(1) : s;
    }

    private LocalDate date(Input row, int i) {
        try {
            LocalDate d = LocalDate.parse(row.value(i));
            if (d.getYear()<1 || d.getYear()>9999) throw error(CsvExportService.HEADERS[i],"Use a four-digit year.");
            return d;
        } catch (DateTimeParseException ex) {
            throw error(CsvExportService.HEADERS[i],"Enter a real date in YYYY-MM-DD format.");
        }
    }

    private StudentForm validate(Input row, List<Program> catalog) {
        var f = new StudentForm();
        f.setRegistrationNumber(row.reg());
        f.setFirstName(row.value(1));
        f.setLastName(row.value(2));
        f.setEmail(row.email());
        f.setPhone(row.value(4));
        f.setDateOfBirth(date(row,5));
        Program program = catalog.stream().filter(p -> p.getDepartmentName().equalsIgnoreCase(row.value(6))
                && (p.getProgramName().equalsIgnoreCase(row.value(7)) || p.getProgramCode().equalsIgnoreCase(row.value(7))))
                .findFirst().orElseThrow(() -> error("Course","Check the active course code or name and its degree."));
        f.setDepartmentId(program.getDepartmentId());
        f.setProgramId(program.getId());
        f.setAcademicYear(row.value(8));
        try { f.setSemester(Integer.valueOf(row.value(9))); }
        catch (NumberFormatException ex) { throw error("Semester","Enter a whole semester number."); }
        f.setAdmissionDate(date(row,10));
        f.setStatus(row.value(11).toUpperCase(Locale.ROOT));
        f.setAddressLine1(row.value(12));
        f.setCity(row.value(13));
        f.setState(row.value(14));
        f.setPostalCode(row.value(15));
        validator.validate(f).stream().sorted(Comparator.comparing(v -> v.getPropertyPath().toString()+v.getMessage()))
                .findFirst().ifPresent(v -> { throw error(v.getPropertyPath().toString(),v.getMessage()); });
        StudentService.validateAcademicFields(f,program);
        return f;
    }

    private record Plan(ImportPreview preview, List<Student> create, List<Student> update) {}

    private Plan plan(byte[] bytes, boolean update, UUID token) {
        var rows = parse(bytes);
        var catalog = programs.findActive();
        var registrations = new HashMap<String,Student>();
        var emails = new HashMap<String,Student>();
        var validWidth = rows.stream().filter(r -> !r.cells().isEmpty()).toList();
        for (int i=0; i<validWidth.size(); i+=BATCH) {
            var chunk = validWidth.subList(i,Math.min(i+BATCH,validWidth.size()));
            for (var s : students.matchImport(chunk.stream().map(Input::reg).toList(),chunk.stream().map(Input::email).toList())) {
                registrations.put(s.getRegistrationNumber(),s);
                emails.put(s.getEmail().toLowerCase(Locale.ROOT),s);
            }
        }
        var items = new ArrayList<Item>();
        var inserts = new ArrayList<Student>();
        var updates = new ArrayList<Student>();
        var seenReg = new HashSet<String>();
        var seenEmail = new HashSet<String>();
        var targets = new HashSet<Long>();
        for (var row : rows) {
            try {
                if (row.cells().isEmpty()) throw error("Row","Expected 18 columns.");
                var form = validate(row,catalog);
                var a = registrations.get(row.reg());
                var b = emails.get(row.email());
                if (a!=null && b!=null && !a.getId().equals(b.getId())) {
                    throw error("Identity","Email and registration belong to different students.");
                }
                Student found = a==null ? b : a;
                if (seenReg.contains(row.reg()) || seenEmail.contains(row.email()) || (found!=null && targets.contains(found.getId()))) {
                    throw error("Identity","Repeated registration, email or update target in this file.");
                }
                seenReg.add(row.reg());
                seenEmail.add(row.email());
                if (found!=null) targets.add(found.getId());
                Action action = found==null ? Action.CREATE : update ? Action.UPDATE : Action.SKIP;
                items.add(new Item(row.number(),row.reg(),row.value(1)+" "+row.value(2),action,
                        found==null ? null : found.getId(),found==null ? null : found.getUpdatedAt(),"",""));
                if (action==Action.CREATE) inserts.add(form.toStudent());
                if (action==Action.UPDATE) updates.add(form.mergeInto(found));
            } catch (BusinessValidationException ex) {
                items.add(new Item(row.number(),"","",Action.INVALID,null,null,ex.getField(),ex.getMessage()));
            }
        }
        return new Plan(new ImportPreview(token,update,List.copyOf(items)),inserts,updates);
    }

    @Transactional(readOnly=true)
    public ImportPreview preview(byte[] bytes, boolean update) {
        return plan(bytes,update,UUID.randomUUID()).preview();
    }

    @Transactional(isolation=Isolation.REPEATABLE_READ)
    public ImportPreview confirm(byte[] bytes, ImportPreview expected) {
        var current = plan(bytes,expected.update(),expected.token());
        if (!expected.equals(current.preview())) throw error("File","Records changed after validation. Validate the CSV again.");
        var inserts = current.create();
        var updates = current.update();
        for (int i=0;i<inserts.size();i+=BATCH) students.insertBatch(inserts.subList(i,Math.min(i+BATCH,inserts.size())));
        for (int i=0;i<updates.size();i+=BATCH) students.updateBatch(updates.subList(i,Math.min(i+BATCH,updates.size())));
        return current.preview();
    }
}
