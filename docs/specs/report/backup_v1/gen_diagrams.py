#!/usr/bin/env python3
"""
Generate crisp vector SVG + high-DPI PNG diagrams matching the exact repo PUML definitions:
- docs/usecase/usecase_overview.puml -> diagrams/usecase_overview.{svg,png}
- docs/usecase/usecase_course_and_assignment.puml -> diagrams/usecase_course_and_assignment.{svg,png}
- docs/database.puml (8 entities incl. GradingRun) -> diagrams/database.{svg,png}
"""

import os
import subprocess
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import Ellipse, FancyBboxPatch, Circle, FancyArrowPatch

OUT_DIR = "/home/kien/grader-rs/docs/specs/report/diagrams"
os.makedirs(OUT_DIR, exist_ok=True)

plt.rcParams["font.family"] = "DejaVu Sans"
plt.rcParams["svg.fonttype"] = "none"  # Keep crisp vector text in SVG!


def draw_actor(ax, x, y, label, scale=1.0):
    head_r = 0.14 * scale
    ax.add_patch(Circle((x, y + 0.36 * scale), head_r, facecolor="white", edgecolor="#0F172A", linewidth=1.6))
    # body
    ax.plot([x, x], [y + 0.22 * scale, y - 0.18 * scale], color="#0F172A", lw=1.6)
    # arms
    ax.plot([x - 0.24 * scale, x + 0.24 * scale], [y + 0.08 * scale, y + 0.08 * scale], color="#0F172A", lw=1.6)
    # legs
    ax.plot([x, x - 0.18 * scale], [y - 0.18 * scale, y - 0.50 * scale], color="#0F172A", lw=1.6)
    ax.plot([x, x + 0.18 * scale], [y - 0.18 * scale, y - 0.50 * scale], color="#0F172A", lw=1.6)
    ax.text(x, y - 0.68 * scale, label, ha="center", va="top", fontsize=9.2, fontweight="bold", color="#0F172A")


def draw_usecase(ax, x, y, w, h, label):
    ell = Ellipse((x, y), w, h, facecolor="#F8FAFC", edgecolor="#1E293B", linewidth=1.2)
    ax.add_patch(ell)
    ax.text(x, y, label, ha="center", va="center", fontsize=8.8, color="#0F172A")


def draw_usecase_overview():
    fig, ax = plt.subplots(figsize=(9.8, 8.2), dpi=300)
    ax.set_xlim(-0.5, 9.5)
    ax.set_ylim(0, 8.2)
    ax.axis("off")

    # System boundary box
    pkg = FancyBboxPatch((3.3, 0.25), 6.0, 7.70, boxstyle="round,pad=0.02,rounding_size=0.06",
                         facecolor="white", edgecolor="#1E293B", linewidth=1.4)
    ax.add_patch(pkg)
    ax.text(6.30, 7.68, "Grader-RS System", ha="center", va="center", fontsize=11.5, fontweight="bold", color="#0F172A")

    # Actors on left (with inheritance arrows to AuthenticatedUser)
    actors = {
        "user": (1.35, 6.75, "AuthenticatedUser"),
        "std":  (1.35, 4.95, "Student"),
        "lec":  (1.35, 2.75, "Lecturer"),
        "adm":  (1.35, 0.90, "Admin"),
    }
    for key, (x, y, lbl) in actors.items():
        draw_actor(ax, x, y, lbl, scale=0.78)

    # Generalization arrows to AuthenticatedUser on the far left (zero overlap with labels)
    for child, rad in (("std", -0.22), ("lec", -0.26), ("adm", -0.30)):
        cx, cy, _ = actors[child]
        arr = FancyArrowPatch((cx - 0.55, cy + 0.08), (0.68, 6.65),
                              arrowstyle="-|>", mutation_scale=12, lw=1.05,
                              color="#475569", connectionstyle=f"arc3,rad={rad}")
        ax.add_patch(arr)

    # Single clean vertical stack of all 12 use cases -> ZERO line crossings!
    ucs = [
        (6.30, 7.15, 4.3, 0.42, "Login", "user"),
        (6.30, 6.62, 4.3, 0.42, "Logout", "user"),
        (6.30, 6.09, 4.3, 0.42, "ChangePassword", "user"),
        (6.30, 5.32, 4.3, 0.42, "SubmitSourceCode", "std"),
        (6.30, 4.78, 4.3, 0.42, "ViewOwnSubmissionResults", "std"),
        (6.30, 4.02, 4.3, 0.42, "ManageCourses", "lec"),
        (6.30, 3.50, 4.3, 0.42, "ManageAssignments", "lec"),
        (6.30, 2.98, 4.3, 0.42, "ManageTestCases", "lec"),
        (6.30, 2.46, 4.3, 0.42, "ReviewStudentSubmissions", "lec"),
        (6.30, 1.94, 4.3, 0.42, "ExportCourseResults", "lec"),
        (6.30, 1.42, 4.3, 0.42, "ViewCourseLeaderboard", "lec"),
        (6.30, 0.72, 4.5, 0.44, "ManageUsersAndPermissions", "adm"),
    ]
    for ux, uy, uw, uh, ulbl, akey in ucs:
        draw_usecase(ax, ux, uy, uw, uh, ulbl)
        ax_x, ax_y, _ = actors[akey]
        ax.plot([ax_x + 0.30, ux - uw / 2], [ax_y + 0.05, uy], color="#334155", lw=1.0)

    plt.tight_layout(pad=0.15)
    plt.savefig(os.path.join(OUT_DIR, "usecase_overview.svg"), format="svg", facecolor="white")
    plt.savefig(os.path.join(OUT_DIR, "usecase_overview.png"), dpi=300, facecolor="white")
    plt.close()


def draw_usecase_course():
    fig, ax = plt.subplots(figsize=(9.2, 4.8), dpi=300)
    ax.set_xlim(0, 9.2)
    ax.set_ylim(0, 4.8)
    ax.axis("off")

    pkg = FancyBboxPatch((2.6, 0.30), 6.25, 4.20, boxstyle="round,pad=0.02,rounding_size=0.06",
                         facecolor="white", edgecolor="#1E293B", linewidth=1.4)
    ax.add_patch(pkg)
    ax.text(5.725, 4.22, "Course & Assignment Management", ha="center", va="center",
            fontsize=11.0, fontweight="bold", color="#0F172A")

    draw_actor(ax, 1.05, 2.40, "Lecturer", scale=0.95)

    ucs = [
        (5.72, 3.68, 4.2, 0.46, "ManageCourses"),
        (5.72, 3.08, 4.2, 0.46, "ManageCourseMembership"),
        (5.72, 2.48, 4.2, 0.46, "ManageAssignments"),
        (5.72, 1.88, 4.2, 0.46, "ManageTestCases"),
        (5.72, 1.28, 4.2, 0.46, "ViewCourseLeaderboard"),
        (5.72, 0.68, 4.2, 0.46, "ExportCourseResults"),
    ]
    for ux, uy, uw, uh, ulbl in ucs:
        draw_usecase(ax, ux, uy, uw, uh, ulbl)
        ax.plot([1.42, ux - uw / 2], [2.45, uy], color="#334155", lw=1.05)

    plt.tight_layout(pad=0.15)
    plt.savefig(os.path.join(OUT_DIR, "usecase_course_and_assignment.svg"), format="svg", facecolor="white")
    plt.savefig(os.path.join(OUT_DIR, "usecase_course_and_assignment.png"), dpi=300, facecolor="white")
    plt.close()


def draw_database_erd():
    dot_src = r'''
digraph ERD {
  graph [rankdir=TB, splines=ortho, nodesep=0.55, ranksep=0.60, bgcolor=white, fontname="DejaVu Sans", pad=0.2];
  node [shape=plaintext, fontname="DejaVu Sans", fontsize=10];
  edge [fontname="DejaVu Sans", fontsize=9, color="#1E293B", penwidth=1.1, arrowhead=none];

  User [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>User (users)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ role : String (STUDENT/LECTURER/ADMIN)</TD></TR>
      <TR><TD ALIGN="LEFT">+ username : String (UQ)</TD></TR>
      <TR><TD ALIGN="LEFT">+ password_hash : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ status : String (ACTIVE/INACTIVE/LOCKED)</TD></TR>
    </TABLE>
  >];

  CourseUser [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>CourseUser (course_users)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ user_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ course_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT"><I>UQ (course_id, user_id)</I></TD></TR>
    </TABLE>
  >];

  Course [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>Course (courses)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ code : String (UQ)</TD></TR>
      <TR><TD ALIGN="LEFT">+ course_name : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ description : Text</TD></TR>
    </TABLE>
  >];

  Assignment [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>Assignment (assignments)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ course_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ created_by_user_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ code : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ title : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ opening_time / closing_time : DateTime</TD></TR>
      <TR><TD ALIGN="LEFT">+ submission_limit : Int</TD></TR>
      <TR><TD ALIGN="LEFT">+ allowed_languages : List (JAVA, PYTHON)</TD></TR>
      <TR><TD ALIGN="LEFT">+ assignment_status : DRAFT/PUBLISHED/CLOSED</TD></TR>
    </TABLE>
  >];

  Submission [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>Submission (submissions)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ assignment_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ user_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ source_code : Text</TD></TR>
      <TR><TD ALIGN="LEFT">+ programming_language : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ status : String (QUEUED..SYSTEM_ERROR)</TD></TR>
      <TR><TD ALIGN="LEFT">+ grade : Decimal</TD></TR>
      <TR><TD ALIGN="LEFT">+ attempt_number : Int</TD></TR>
    </TABLE>
  >];

  Test [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>Test (tests)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ assignment_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ name : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ input / expected_output : Text</TD></TR>
      <TR><TD ALIGN="LEFT">+ is_public : Boolean</TD></TR>
      <TR><TD ALIGN="LEFT">+ display_order : Int</TD></TR>
      <TR><TD ALIGN="LEFT">+ time_limit_ms : Long</TD></TR>
      <TR><TD ALIGN="LEFT">+ memory_limit_kib : Long</TD></TR>
    </TABLE>
  >];

  GradingRun [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>GradingRun (grading_runs)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ submission_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ triggered_by_user_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ reason : Text</TD></TR>
      <TR><TD ALIGN="LEFT">+ status : QUEUED/RUNNING/COMPLETED/FAILED</TD></TR>
      <TR><TD ALIGN="LEFT">+ grade : Decimal</TD></TR>
      <TR><TD ALIGN="LEFT">+ created_at / started_at / finished_at : DateTime</TD></TR>
    </TABLE>
  >];

  SubmissionTest [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>SubmissionTest (submission_tests)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ grading_run_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ test_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ status : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ actual_output : Text</TD></TR>
      <TR><TD ALIGN="LEFT">+ memory_used_kib : Long</TD></TR>
      <TR><TD ALIGN="LEFT">+ execution_time_ms : Long</TD></TR>
    </TABLE>
  >];

  { rank=same; User; CourseUser; Course; }
  { rank=same; Submission; Test; }
  { rank=same; GradingRun; SubmissionTest; }

  User -> CourseUser [taillabel="1 ", headlabel=" 0..*", weight=10];
  CourseUser -> Course [taillabel="0..* ", headlabel=" 1", weight=10];
  Course -> Assignment [taillabel="1 ", headlabel=" 0..*"];
  User -> Assignment [taillabel="1 ", headlabel=" 0..*"];
  User -> Submission [taillabel="1 ", headlabel=" 0..*"];
  Assignment -> Submission [taillabel="1 ", headlabel=" 0..*"];
  Assignment -> Test [taillabel="1 ", headlabel=" 0..*"];
  Submission -> GradingRun [taillabel="1 ", headlabel=" 0..*"];
  GradingRun -> SubmissionTest [taillabel="1 ", headlabel=" 0..*"];
  Test -> SubmissionTest [taillabel="1 ", headlabel=" 0..*"];
}
'''
    dot_path = os.path.join(OUT_DIR, "database.dot")
    with open(dot_path, "w", encoding="utf-8") as f:
        f.write(dot_src)
    subprocess.run(["dot", "-Tsvg", dot_path, "-o", os.path.join(OUT_DIR, "database.svg")], check=True)
    subprocess.run(["dot", "-Tpng", "-Gdpi=260", dot_path, "-o", os.path.join(OUT_DIR, "database.png")], check=True)
    os.remove(dot_path)


if __name__ == "__main__":
    draw_usecase_overview()
    draw_usecase_course()
    draw_database_erd()
    print("Generated SVG & PNG diagrams successfully in", OUT_DIR)
