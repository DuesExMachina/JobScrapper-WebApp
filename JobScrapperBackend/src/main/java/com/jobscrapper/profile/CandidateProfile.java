package com.jobscrapper.profile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.jobscrapper.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "candidate_profiles")
public class CandidateProfile {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	private User user;

	@Column(name = "source_file_name")
	private String sourceFileName;

	@Column(name = "full_name")
	private String fullName;

	private String email;
	private String phone;
	private String location;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private List<String> skills = new ArrayList<>();

	@Column(name = "total_experience_years", precision = 5, scale = 1)
	private BigDecimal totalExperienceYears;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "work_experience", nullable = false, columnDefinition = "jsonb")
	private List<WorkExperienceEntry> workExperience = new ArrayList<>();

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private List<String> designations = new ArrayList<>();

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private List<String> companies = new ArrayList<>();

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private List<String> education = new ArrayList<>();

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private List<String> certifications = new ArrayList<>();

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private List<String> projects = new ArrayList<>();

	@Column(columnDefinition = "text")
	private String summary;

	protected CandidateProfile() {
	}

	public Long getId() { return id; }
	public User getUser() { return user; }
	public void setUser(User user) { this.user = user; }
	public String getSourceFileName() { return sourceFileName; }
	public void setSourceFileName(String sourceFileName) { this.sourceFileName = sourceFileName; }
	public String getFullName() { return fullName; }
	public void setFullName(String fullName) { this.fullName = fullName; }
	public String getEmail() { return email; }
	public void setEmail(String email) { this.email = email; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getLocation() { return location; }
	public void setLocation(String location) { this.location = location; }
	public List<String> getSkills() { return skills; }
	public void setSkills(List<String> skills) { this.skills = skills; }
	public BigDecimal getTotalExperienceYears() { return totalExperienceYears; }
	public void setTotalExperienceYears(BigDecimal totalExperienceYears) { this.totalExperienceYears = totalExperienceYears; }
	public List<WorkExperienceEntry> getWorkExperience() { return workExperience; }
	public void setWorkExperience(List<WorkExperienceEntry> workExperience) { this.workExperience = workExperience; }
	public List<String> getDesignations() { return designations; }
	public void setDesignations(List<String> designations) { this.designations = designations; }
	public List<String> getCompanies() { return companies; }
	public void setCompanies(List<String> companies) { this.companies = companies; }
	public List<String> getEducation() { return education; }
	public void setEducation(List<String> education) { this.education = education; }
	public List<String> getCertifications() { return certifications; }
	public void setCertifications(List<String> certifications) { this.certifications = certifications; }
	public List<String> getProjects() { return projects; }
	public void setProjects(List<String> projects) { this.projects = projects; }
	public String getSummary() { return summary; }
	public void setSummary(String summary) { this.summary = summary; }

	public record WorkExperienceEntry(String designation, String company, String period, String description) {
	}
}