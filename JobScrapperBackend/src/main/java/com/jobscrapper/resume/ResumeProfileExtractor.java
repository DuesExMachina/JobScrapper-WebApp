package com.jobscrapper.resume;

import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

@Component
public class ResumeProfileExtractor {

    private static final Pattern EMAIL = Pattern.compile("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b");
    private static final Pattern PHONE = Pattern.compile("(?<!\\w)\\+?\\d[\\d()./ -]{6,}\\d(?!\\w)");
    private static final Pattern LOCATION = Pattern.compile("(?i)^(?:location|based in|address)\\s*[:\\-]\\s*(.+)$");
    private static final Pattern EXPLICIT_EXPERIENCE = Pattern.compile(
            "(?i)(\\d{1,2}(?:\\.\\d+)?)\\s*\\+?\\s*(?:years?|yrs?)(?:\\s+(\\d{1,2})\\s*months?)?");
    private static final Pattern PERIOD = Pattern.compile(
            "(?i)((?:(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\\s+)?(?:19|20)\\d{2}|\\d{1,2}/(?:19|20)\\d{2})\\s*(?:-|–|—|\\bto\\b)\\s*((?:(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\\s+)?(?:19|20)\\d{2}|\\d{1,2}/(?:19|20)\\d{2}|present|current|now)");
    private static final Pattern DESIGNATION_WORDS = Pattern.compile(
            "(?i)\\b(engineer|developer|manager|analyst|designer|architect|scientist|consultant|intern|director|lead|specialist|administrator|coordinator|officer|executive|teacher|professor|nurse|technician|sales|product|research|founder|owner|associate|principal|staff|president|accountant|editor|writer|recruiter|operator)\\b");
    private static final Pattern BULLET_PREFIX = Pattern.compile("^\\s*(?:[-*•▪◦‣]|\\d+[.)])\\s*");
    private static final int MAX_SECTION_ITEMS = 40;

    private static final List<String> SKILL_DICTIONARY = List.of(
            "Java", "JavaScript", "TypeScript", "Python", "C++", "C#", ".NET", "Go", "Golang", "Rust", "Ruby",
            "PHP", "Kotlin", "Swift", "SQL", "PostgreSQL", "MySQL", "MongoDB", "Redis", "Oracle", "Spring Boot",
            "Spring", "React", "Angular", "Vue", "Node.js", "Express", "HTML", "CSS", "REST", "GraphQL", "gRPC",
            "Docker", "Kubernetes", "AWS", "Azure", "Google Cloud", "GCP", "Terraform", "Jenkins", "Git", "Linux",
            "Kafka", "RabbitMQ", "CI/CD", "Machine Learning", "Deep Learning", "TensorFlow", "PyTorch", "NLP",
            "Data Analysis", "Pandas", "NumPy", "Tableau", "Power BI", "Excel", "Agile", "Scrum", "Project Management",
            "Figma", "Photoshop", "Cybersecurity", "Networking", "Salesforce");

    public ExtractedCandidateProfile extract(String text) {
        List<String> lines = text == null ? List.of()
                : text.lines().map(String::trim).filter(line -> !line.isBlank()).toList();
        EnumMap<Section, List<String>> sections = splitSections(lines);
        List<String> headerLines = headerLines(lines);
        String allText = String.join("\n", lines);
        String experienceText = String.join("\n", sections.getOrDefault(Section.EXPERIENCE, List.of()));

        List<ExtractedCandidateProfile.WorkExperience> workExperience = extractWorkExperience(
                sections.getOrDefault(Section.EXPERIENCE, List.of()));
        List<String> designations = unique(workExperience.stream()
                .map(ExtractedCandidateProfile.WorkExperience::designation).toList());
        List<String> companies = unique(workExperience.stream()
                .map(ExtractedCandidateProfile.WorkExperience::company).toList());
        List<String> skills = extractSkills(sections.getOrDefault(Section.SKILLS, List.of()), allText);

        return new ExtractedCandidateProfile(
                findName(headerLines),
                findFirst(EMAIL, allText),
                findPhone(headerLines),
                findLocation(headerLines),
                skills,
                extractExperienceYears(sections, workExperience),
                workExperience,
                designations,
                companies,
                sectionItems(sections, Section.EDUCATION),
                sectionItems(sections, Section.CERTIFICATIONS),
                sectionItems(sections, Section.PROJECTS),
                joinSection(sections, Section.SUMMARY));
    }

    private EnumMap<Section, List<String>> splitSections(List<String> lines) {
        EnumMap<Section, List<String>> sections = new EnumMap<>(Section.class);
        Section active = null;
        for (String line : lines) {
            String heading = line;
            String inlineText = "";
            int colon = line.indexOf(':');
            if (colon > 0 && colon < 45) {
                heading = line.substring(0, colon);
                inlineText = line.substring(colon + 1).trim();
            }
            Section section = sectionFor(heading);
            if (section != null) {
                active = section;
                sections.computeIfAbsent(active, ignored -> new ArrayList<>());
                if (!inlineText.isBlank())
                    sections.get(active).add(inlineText);
            } else if (active != null) {
                sections.get(active).add(line);
            }
        }
        return sections;
    }

    private Section sectionFor(String heading) {
        String normalized = heading.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "").trim();
        return switch (normalized) {
            case "summary", "professionalsummary", "careersummary", "profile", "professionalprofile", "objective" ->
                Section.SUMMARY;
            case "skills", "technicalskills", "corecompetencies", "competencies", "skillsandtechnologies",
                    "technicalexpertise" ->
                Section.SKILLS;
            case "experience", "workexperience", "professionalexperience", "employmenthistory", "workhistory" ->
                Section.EXPERIENCE;
            case "education", "academicbackground", "academicqualifications", "educationalbackground" ->
                Section.EDUCATION;
            case "certifications", "certificates", "licensesandcertifications", "certificationsandlicenses" ->
                Section.CERTIFICATIONS;
            case "projects", "selectedprojects", "personalprojects", "keyprojects" -> Section.PROJECTS;
            default -> null;
        };
    }

    private List<String> headerLines(List<String> lines) {
        List<String> result = new ArrayList<>();
        for (String line : lines) {
            if (sectionFor(line) != null)
                break;
            result.add(line);
            if (result.size() >= 12)
                break;
        }
        return result;
    }

    private String findName(List<String> lines) {
        for (String line : lines) {
            if (line.length() > 70 || line.contains("@") || line.matches(".*\\d{3,}.*")
                    || line.toLowerCase(Locale.ROOT).contains("resume"))
                continue;
            if (line.split("\\s+").length >= 2 && !line.contains("|"))
                return line;
        }
        return null;
    }

    private String findPhone(List<String> lines) {
        for (String line : lines) {
            Matcher matcher = PHONE.matcher(line);
            if (matcher.find()) {
                String candidate = matcher.group().trim();
                long digits = candidate.chars().filter(Character::isDigit).count();
                if (digits >= 8 && digits <= 15)
                    return candidate;
            }
        }
        return null;
    }

    private String findLocation(List<String> lines) {
        for (String line : lines) {
            Matcher matcher = LOCATION.matcher(line);
            if (matcher.matches())
                return matcher.group(1).trim();
        }
        return null;
    }

    private String findFirst(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group().trim() : null;
    }

    private List<String> extractSkills(List<String> skillSection, String allText) {
        if (skillSection.isEmpty()) {
            return unique(SKILL_DICTIONARY.stream()
                    .filter(skill -> Pattern.compile("(?i)(?<![A-Za-z0-9])" + Pattern.quote(skill) + "(?![A-Za-z0-9])")
                            .matcher(allText).find())
                    .toList());
        }

        List<String> values = new ArrayList<>();
        for (String line : skillSection) {
            String cleaned = cleanLine(line);
            int labelSeparator = cleaned.indexOf(':');
            if (labelSeparator >= 0 && labelSeparator < 32)
                cleaned = cleaned.substring(labelSeparator + 1);
            for (String item : cleaned.split("[,;|•·]"))
                values.add(item.trim());
        }
        return unique(values);
    }

    private List<ExtractedCandidateProfile.WorkExperience> extractWorkExperience(List<String> lines) {
        List<Integer> periodIndexes = new ArrayList<>();
        for (int index = 0; index < lines.size(); index++) {
            if (PERIOD.matcher(lines.get(index)).find())
                periodIndexes.add(index);
        }

        List<ExtractedCandidateProfile.WorkExperience> entries = new ArrayList<>();
        for (int periodNumber = 0; periodNumber < periodIndexes.size(); periodNumber++) {
            int periodIndex = periodIndexes.get(periodNumber);
            int previousPeriod = periodNumber == 0 ? -1 : periodIndexes.get(periodNumber - 1);
            int nextPeriod = periodNumber + 1 == periodIndexes.size() ? lines.size()
                    : periodIndexes.get(periodNumber + 1);
            List<String> before = lines.subList(Math.max(previousPeriod + 1, periodIndex - 4), periodIndex);
            List<String> after = lines.subList(periodIndex + 1, Math.min(nextPeriod, periodIndex + 6));
            List<String> context = new ArrayList<>(before);
            context.addAll(after.stream().filter(line -> !isBullet(line)).toList());
            RoleCompany roleCompany = extractRoleCompany(context);
            List<String> descriptionLines = lines.subList(periodIndex + 1, nextPeriod).stream()
                    .filter(this::isBullet)
                    .map(this::cleanLine)
                    .limit(8)
                    .toList();
            String period = PERIOD.matcher(lines.get(periodIndex)).replaceAll("$1 - $2").trim();
            entries.add(new ExtractedCandidateProfile.WorkExperience(
                    roleCompany.designation(), roleCompany.company(), period, String.join(" ", descriptionLines)));
        }
        return List.copyOf(entries);
    }

    private RoleCompany extractRoleCompany(List<String> context) {
        for (String line : context) {
            String[] parts = line.split("(?i)\\s+(?:at|@)\\s+|\\s+[|•]\\s+|\\s+[–—-]\\s+", 2);
            if (parts.length == 2) {
                String left = cleanLine(parts[0]);
                String right = cleanLine(parts[1]);
                if (looksLikeDesignation(left))
                    return new RoleCompany(left, right);
                if (looksLikeDesignation(right))
                    return new RoleCompany(right, left);
            }
        }
        String designation = context.stream().map(this::cleanLine).filter(this::looksLikeDesignation).findFirst()
                .orElse(null);
        return new RoleCompany(designation, findCompany(context, designation));
    }

    private String findCompany(List<String> context, String designation) {
        for (String line : context) {
            if (line.equals(designation) || looksLikeDesignation(line) || isBullet(line))
                continue;
            String candidate = cleanLine(line);
            if (candidate.length() <= 80)
                return candidate;
        }
        return null;
    }

    private boolean looksLikeDesignation(String line) {
        return DESIGNATION_WORDS.matcher(line).find();
    }

    private boolean isBullet(String line) {
        return BULLET_PREFIX.matcher(line).find();
    }

    private Double extractExperienceYears(
            Map<Section, List<String>> sections,
            List<ExtractedCandidateProfile.WorkExperience> workExperience) {
        String likelyExperienceText = joinSection(sections, Section.SUMMARY) + "\n"
                + String.join("\n", sections.getOrDefault(Section.EXPERIENCE, List.of()));
        Matcher explicit = EXPLICIT_EXPERIENCE.matcher(likelyExperienceText);
        if (explicit.find()) {
            double years = Double.parseDouble(explicit.group(1));
            if (explicit.group(2) != null)
                years += Integer.parseInt(explicit.group(2)) / 12.0;
            return roundOneDecimal(years);
        }

        List<YearInterval> intervals = new ArrayList<>();
        for (ExtractedCandidateProfile.WorkExperience experience : workExperience) {
            Matcher matcher = PERIOD.matcher(experience.period());
            if (!matcher.find())
                continue;
            YearMonth start = parseYearMonth(matcher.group(1), false);
            YearMonth end = parseYearMonth(matcher.group(2), true);
            if (start != null && end != null && !end.isBefore(start))
                intervals.add(new YearInterval(start, end));
        }
        return mergeIntervalsToYears(intervals);
    }

    private YearMonth parseYearMonth(String value, boolean end) {
        String cleaned = value.trim();
        if (cleaned.matches("(?i)present|current|now"))
            return YearMonth.now();
        Matcher numericMonth = Pattern.compile("(\\d{1,2})/(\\d{4})").matcher(cleaned);
        if (numericMonth.matches())
            return YearMonth.of(Integer.parseInt(numericMonth.group(2)), Integer.parseInt(numericMonth.group(1)));
        Matcher year = Pattern.compile("(?:19|20)\\d{2}").matcher(cleaned);
        if (!year.find())
            return null;
        int month = end ? 12 : 1;
        String monthWord = cleaned.substring(0, year.start()).trim().toLowerCase(Locale.ROOT);
        if (!monthWord.isBlank()) {
            String prefix = monthWord.substring(0, Math.min(3, monthWord.length()));
            month = switch (prefix) {
                case "jan" -> 1;
                case "feb" -> 2;
                case "mar" -> 3;
                case "apr" -> 4;
                case "may" -> 5;
                case "jun" -> 6;
                case "jul" -> 7;
                case "aug" -> 8;
                case "sep" -> 9;
                case "oct" -> 10;
                case "nov" -> 11;
                case "dec" -> 12;
                default -> month;
            };
        }
        return YearMonth.of(Integer.parseInt(year.group()), month);
    }

    private Double mergeIntervalsToYears(List<YearInterval> intervals) {
        if (intervals.isEmpty())
            return null;
        intervals.sort(Comparator.comparing(YearInterval::start));
        YearMonth start = intervals.get(0).start();
        YearMonth end = intervals.get(0).end();
        long months = 0;
        for (int index = 1; index < intervals.size(); index++) {
            YearInterval next = intervals.get(index);
            if (!next.start().isAfter(end.plusMonths(1))) {
                if (next.end().isAfter(end))
                    end = next.end();
            } else {
                months += ChronoUnit.MONTHS.between(start, end) + 1;
                start = next.start();
                end = next.end();
            }
        }
        months += ChronoUnit.MONTHS.between(start, end) + 1;
        return roundOneDecimal(months / 12.0);
    }

    private Double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private List<String> sectionItems(Map<Section, List<String>> sections, Section section) {
        return unique(sections.getOrDefault(section, List.of()).stream()
                .map(this::cleanLine)
                .filter(item -> !item.isBlank())
                .limit(MAX_SECTION_ITEMS)
                .toList());
    }

    private String joinSection(Map<Section, List<String>> sections, Section section) {
        String joined = String
                .join(" ", sections.getOrDefault(section, List.of()).stream().map(this::cleanLine).toList()).trim();
        return joined.isBlank() ? null : joined;
    }

    private List<String> unique(List<String> values) {
        LinkedHashMap<String, String> unique = new LinkedHashMap<>();
        for (String value : values) {
            String cleaned = cleanLine(value);
            if (!cleaned.isBlank())
                unique.putIfAbsent(cleaned.toLowerCase(Locale.ROOT), cleaned);
        }
        return List.copyOf(unique.values());
    }

    private String cleanLine(String line) {
        return line == null ? "" : BULLET_PREFIX.matcher(line).replaceFirst("").replaceAll("\\s+", " ").trim();
    }

    private enum Section {
        SUMMARY, SKILLS, EXPERIENCE, EDUCATION, CERTIFICATIONS, PROJECTS
    }

    private record RoleCompany(String designation, String company) {
    }

    private record YearInterval(YearMonth start, YearMonth end) {
    }
}