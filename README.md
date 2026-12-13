# Hospital Management - Applied DevOps project

Graduate study, Software Engineering, 3rd semester. Author: Lara Babić.

This is a small administrative web application for a hospital. I built it so
that I could demonstrate a working DevOps pipeline around it. Every change goes
from a written requirement to an issue, then a branch, then a pull request, and
from there it is built, tested, packaged, published and monitored automatically.

The application itself is kept simple on purpose. The pipeline is the part this
project is really about.

**Application:** Java 25, Spring Boot 4.1.2, Thymeleaf, Spring Data JPA,
Spring Security, PostgreSQL 17, Flyway, Maven.

**Pipeline:** GitHub Issues, Projects, Actions on a self-hosted runner, GHCR,
Docker Compose, JUnit 5 with Testcontainers, Playwright, Prometheus, Grafana.

---

## 1. Requirements analysis

### 1.1 How I derived the requirements

The project scenario is written as prose about how hospital staff work. I went
through it sentence by sentence and wrote down every obligation it places on the
system as one requirement. Sentences about how well the system has to behave,
rather than what it has to do, went into the non-functional list instead.

I followed three rules while doing this.

**One requirement says one thing.** The scenario says staff should be able to
search for a patient and view their information. I made that two requirements,
because search and view are separate screens and either one can break on its own.

**Every requirement names a role.** The scenario restricts what each role can
do, so if I write a requirement without saying who performs it, I can't check it
against the access rules later.

**Every requirement has to be observable.** If I couldn't think of a way to show
it working in the running application, I either reworded it until I could, or
moved it to the non-functional list.

Requirements marked Must are needed for the application to match the scenario.
Should means it makes the demonstration better but I could drop it.

### 1.2 Functional requirements

#### Patient management

| ID | Requirement | Role | Priority |
|----|-------------|------|----------|
| FR-01 | Register a new patient with first name, last name, date of birth, contact details and address | Receptionist | Must |
| FR-02 | Search for patients by name | Receptionist, Doctor, Administrator | Must |
| FR-03 | View a single patient's full details | Receptionist, Doctor, Administrator | Must |
| FR-04 | Edit a patient's details, for example when they change their phone number | Receptionist | Must |
| FR-05 | Deactivate a patient record without deleting it, so previous appointments stay intact | Receptionist | Must |
| FR-06 | Reactivate a patient who was deactivated earlier | Receptionist | Should |

#### Doctor management

| ID | Requirement | Role | Priority |
|----|-------------|------|----------|
| FR-07 | Register a doctor with name, contact details and medical specialization | Administrator | Must |
| FR-08 | View the list of doctors and a single doctor's details | Administrator | Must |
| FR-09 | Update a doctor's details | Administrator | Must |
| FR-10 | Deactivate a doctor who is no longer available | Administrator | Must |
| FR-11 | See which doctors are currently available to take appointments | Receptionist | Must |
| FR-12 | Filter available doctors by specialization | Receptionist | Should |

#### Appointment management

| ID | Requirement | Role | Priority |
|----|-------------|------|----------|
| FR-13 | Schedule an appointment by picking a patient and a doctor and entering date, time and reason for the visit | Receptionist | Must |
| FR-14 | Refuse an appointment that would give one doctor two appointments at the same date and time | Receptionist | Must |
| FR-15 | View all existing appointments | Receptionist, Administrator | Must |
| FR-16 | Update an existing appointment | Receptionist | Must |
| FR-17 | Cancel an appointment, which frees the doctor's slot again | Receptionist | Must |
| FR-18 | Mark an appointment as scheduled, completed or cancelled | Receptionist, Doctor | Must |

#### Medical records

| ID | Requirement | Role | Priority |
|----|-------------|------|----------|
| FR-19 | See the patients who have appointments with the signed-in doctor | Doctor | Must |
| FR-20 | Record what happened at a consultation: date of visit, diagnosis and notes | Doctor | Must |
| FR-21 | View a patient's previous medical records | Doctor | Must |
| FR-22 | Export the signed-in doctor's medical records as a CSV report | Doctor | Must |

#### Authentication and access control

| ID | Requirement | Role | Priority |
|----|-------------|------|----------|
| FR-23 | Make users sign in before they reach any protected page | All | Must |
| FR-24 | Tell the receptionist, doctor and administrator roles apart | All | Must |
| FR-25 | Let a receptionist manage patients and appointments, but not medical notes | Receptionist | Must |
| FR-26 | Let an administrator manage doctors and user accounts | Administrator | Must |
| FR-27 | Limit a doctor to the appointments and medical information they are allowed to see | Doctor | Must |
| FR-28 | Let users sign out | All | Must |

### 1.3 Non-functional requirements

| ID | Requirement | How I verify it |
|----|-------------|-----------------|
| NFR-01 | A normal request finishes within two seconds under the demonstration workload | Request duration histogram in Grafana, with buckets at 100 ms, 500 ms, 1 s and 2 s |
| NFR-02 | The application stays available during normal operation | Container healthcheck polls the liveness probe |
| NFR-03 | The application recovers on its own after an application or container failure | Docker restart policy and healthcheck. I demonstrate it by stopping the application process inside the container and watching the dashboard dip and recover (see 7.5) |
| NFR-04 | Passwords are never stored as plain text | BCrypt hashes in the database, which you can see by querying the `app_user` table |
| NFR-05 | Role permissions are enforced on the server, not just hidden in the interface | Integration tests ask for forbidden URLs directly and expect HTTP 403 |
| NFR-06 | The application runs as a container image and behaves the same anywhere | Image published to GHCR and started with `docker compose` |
| NFR-07 | Every change is built, tested and packaged automatically before it can be merged | GitHub Actions pipeline, set as a required status check on `main` |
| NFR-08 | The database schema is versioned and applied automatically | Flyway migrations run at startup and Hibernate validates the result |

Two of these are worth explaining.

NFR-01 is the only number the scenario actually gives me, and it is why the
application records a histogram of request times instead of an average. An
average would hide the slow requests. A histogram with a bucket at two seconds
tells me directly how many requests met the target.

NFR-03 is what makes the deployment part of this project worth anything. If I
have to restart the application by hand then I haven't really delivered it. The
healthcheck has to work without signing in, which is why the liveness endpoint
is the only URL besides the login page that is public.

### 1.4 Task decomposition

I grouped the requirements into eight epics. Each epic is a label in GitHub
Issues, and each task below is one issue with its own Definition of Done,
tracked on the project board in section 3.

I sized the tasks so that one branch and one pull request finish one task. Where
a requirement was too big for that, like patient management, I split it between
reading data and changing it, because those need different tests.

| Epic | Task | Covers |
|------|------|--------|
| **E1 Foundation** | T-01 Project setup, build configuration and container image | — |
| | T-02 Database schema and seed data | NFR-08 |
| **E2 Security** | T-03 Sign in and sign out with hashed passwords | FR-23, FR-28, NFR-04 |
| | T-04 Role based access rules for the three roles | FR-24 – FR-27, NFR-05 |
| **E3 Patients** | T-05 Register and edit a patient | FR-01, FR-04 |
| | T-06 Search and view patients | FR-02, FR-03 |
| | T-07 Deactivate and reactivate a patient | FR-05, FR-06 |
| **E4 Doctors** | T-08 Register and edit a doctor | FR-07, FR-09 |
| | T-09 List doctors, view details, filter by specialization | FR-08, FR-11, FR-12 |
| | T-10 Deactivate a doctor | FR-10 |
| **E5 Appointments** | T-11 Schedule an appointment | FR-13 |
| | T-12 Stop a doctor being double booked | FR-14 |
| | T-13 View, update and cancel appointments | FR-15 – FR-18 |
| **E6 Medical records** | T-14 Doctor's own appointments and patients | FR-19 |
| | T-15 Record and view consultation outcomes | FR-20, FR-21 |
| | T-16 CSV export of a doctor's records | FR-22 |
| **E7 Delivery** | T-17 Continuous integration pipeline | NFR-07 |
| | T-18 Continuous delivery to GHCR with artifacts | NFR-06 |
| | T-19 End to end tests in the pipeline | verifies FR-13, FR-14, FR-22 |
| | T-20 Monitoring and dashboards | NFR-01, NFR-02, NFR-03 |
| **E8 Documentation** | T-21 Project documentation in the README | the written analysis |

That is 21 tasks covering 28 functional and 8 non-functional requirements. Each
requirement is built by exactly one task. This is the decomposition as I wrote
it at the start, and I have left it that way; one further task and three defects
were added while building, and section 3.4 lists them. T-19 shows up against three of them a
second time because it tests them rather than builds them. The four tasks in E7
are the DevOps work that this project is actually marked on.

T-21 is the odd one out. The written sections of this README are not features, so
they do not belong to any of the application tasks, but every change to the
repository still needs an issue behind it. I keep one documentation issue open and
reference it from each pull request that adds a section.

---

## 2. Version control and branching strategy

### 2.1 Why this choice matters

Version control is not just somewhere to keep the code. The branching strategy
decides when code gets integrated, when it gets reviewed, and whether the CI
pipeline has anything useful to say. If work sits on separate branches for
weeks, the pipeline is testing code that nobody has combined yet. It will keep
reporting success right up to the day everything is merged and breaks.

I looked at three strategies.

### 2.2 Gitflow

Gitflow has two permanent branches, `main` and `develop`, plus three temporary
kinds: `feature/*` off `develop`, `release/*` for stabilising a version, and
`hotfix/*` straight off `main` for production bugs. Code only reaches `main`
through a release branch, so `main` always holds a released version.

**Advantages**

- You can always tell which version is released, because `main` only moves at a release.
- Two versions can be worked on at once. A release branch gets stabilised while new features carry on in `develop`.
- Hotfixes have their own path, so an urgent fix doesn't drag unreleased work into production with it.
- It suits a team big enough that different people are working on different releases.

**Disadvantages**

- Five branch types is a lot of process for one developer with no releases to manage.
- Feature branches are meant to be long-lived, so integration gets put off and conflicts pile up.
- It weakens CI. The pipeline tests `feature/x` and `develop` separately and only tests the combination later.
- Having two permanent branches means deciding which one every change belongs on, and in this project that question has no interesting answer.

### 2.3 Trunk-based development

Everyone commits to one branch, the trunk. If branches are used at all they live
for hours, not days. Unfinished work is hidden behind feature flags instead of
being kept on a branch.

**Advantages**

- Integration happens all the time, so conflicts stay small and you find them immediately.
- The pipeline is always testing the code that will actually ship, because there is only one line of development.
- Almost no overhead. There are no branch types to think about.
- The DevOps literature consistently links it to teams that deliver well.

**Disadvantages**

- In its strict form changes land on the trunk without review, and this project has to demonstrate pull requests.
- Feature flags bring their own complexity and have to be removed afterwards. On a project this size they would cost more than they save.
- An unfinished change on the trunk can leave the application half working, with no branch to keep it off.
- It needs a fast, trustworthy test suite, because there is no branch to catch a mistake on.

### 2.4 GitHub Flow

One permanent branch, `main`, which is always deployable. Every change is made
on a short-lived branch off `main`, opened as a pull request, checked by the
pipeline, reviewed and merged within a day or two. There are no release
branches. A release is a tag on `main`.

**Advantages**

- Keeps the short-lived branches and constant integration of trunk-based development.
- Adds the pull request as a review point, which is exactly where the pipeline runs.
- One permanent branch, so there is never a question about where a change goes.
- The issue, the branch and the pull request form a chain you can follow in the GitHub interface, which is what this project asks for.

**Disadvantages**

- No way to stabilise one version while building the next, so it doesn't suit software shipped as numbered releases.
- `main` is only as deployable as the tests are honest. With weak tests the whole model quietly fails.

### 2.5 Comparison

| | Gitflow | Trunk-based | GitHub Flow |
|---|---|---|---|
| Permanent branches | 2 | 1 | 1 |
| Branch lifetime | days to weeks | hours | hours to days |
| Review point | release branch | after merge, if at all | pull request, before merge |
| Integration frequency | low | continuous | high |
| Pipeline tests what ships | not until release | yes | yes, at the pull request |
| Parallel releases | yes | no | no |
| Suits | large teams, versioned products | large teams with mature tests | small teams, continuously delivered web apps |
| Process overhead | high | low | low |

### 2.6 What I chose and why

I chose **GitHub Flow**.

Gitflow is built around coordination. It coordinates people working on different
releases, and it separates a released version from work in progress. I am one
person and this project has no releases, so neither problem exists here. If I
used Gitflow I would end up with a `develop` branch that never does anything,
and if someone asked me what it was protecting against I would not have an
answer.

Strict trunk-based development is out for a different reason. The project has to
show the chain from requirement to issue to branch to pull request, and
committing straight to the trunk removes the pull request completely.

GitHub Flow keeps what makes trunk-based development good, which is one line of
development, short branches and constant integration, and adds the review gate
the task wants. I think of it as trunk-based development with a required check
in front of it rather than a different idea altogether.

Two other things pushed me the same way. The application is delivered
continuously as a container image, so every merge to `main` publishes to GHCR
and there is no customer sitting on last month's version waiting for a patch.
And because a branch only lives a day, the pipeline is always testing something
almost identical to `main`, which means a green build actually tells me
something. With a Gitflow feature branch open for two weeks, green would only
mean the branch works by itself.

What I give up is the ability to stabilise one version while building the next.
I am accepting that deliberately, because nothing in this project would ever use
it.

### 2.7 The rules I follow

| Rule | Value |
|---|---|
| Permanent branch | `main`, always deployable |
| Branch naming | `feature/<issue-number>-<short-description>`, or `fix/<issue-number>-<short-description>` for bugs |
| Branch lifetime | Opened and merged within a day or two |
| Merge method | Squash merge, so one task becomes one commit on `main` |
| Branch deletion | Automatic after merge |
| Direct pushes to `main` | Blocked by branch protection |
| Required to merge | The CI pipeline has to pass |
| Commit messages | Lower case, saying what was added or changed, for example `added appointment service with double booking check` |

I squash merge so the history of `main` reads as one commit per finished task,
each one traceable back to the issue that asked for it. The individual commits
are still there inside the pull request if anyone wants to see them.

Branch protection is on for `main`. Direct pushes are refused and the pipeline
is a required check. Without that the process would just be a convention, and
nothing in the repository would show whether I had actually followed it.

There is one exception visible in the history and I would rather state it than
leave it to be found. The foundation commits, which are tasks T-01 and T-02 plus
the requirements analysis, went straight onto `main` before branch protection
was switched on. At that point there was no pipeline to run and nothing to
review against. Everything from T-03 onwards follows the process above: an
issue, a branch named after it, a pull request, a passing pipeline and a squash
merge.

---

## 3. Tracking the work

### 3.1 Where the work lives

All of the work is tracked in the GitHub repository itself rather than in a
separate tool. Issues hold the requirements, the tasks and any defects. The
project board shows where each one has got to.

**Board:** <https://github.com/users/babiclara/projects/1>

Each of the 21 tasks from section 1.4 is one issue, numbered so that issue 7 is
task T-07. Every issue carries two labels: the epic it belongs to, and whether
it is a task or a defect. The epic labels are the eight from section 1.4, so
filtering the issue list by `E5 Appointments` gives exactly the appointment work.

The board has four columns.

| Column | Meaning |
|---|---|
| Todo | Not started. No branch exists yet |
| In Progress | A branch is open and I am working on it |
| In Review | A pull request is open and the pipeline is running against it |
| Done | Merged, and every box in the Definition of Done is ticked |

In Review exists as a separate column because a pull request waiting on the
pipeline is not the same as work still being written. If I merged those two
states I could not tell, looking at the board, whether something was unfinished
or just waiting for a build.

### 3.2 Definition of Done

Every issue has a Definition of Done written as a checklist. I wrote a specific
one for each task rather than reusing a template, because a generic checklist
like "code written, tests pass, merged" would be true of almost anything and
would not tell me whether the task was actually finished.

Take T-12, the double booking rule. Its Definition of Done is:

- [ ] Booking a second appointment for the same doctor at the same instant is refused
- [ ] The receptionist sees a readable message naming the doctor and the time
- [ ] Nothing is written to the database when a booking is refused
- [ ] The rule is also enforced by a database constraint, so two simultaneous requests cannot both succeed
- [ ] Cancelling an appointment frees the slot so it can be booked again
- [ ] Unit test for the service rule and integration test for the database constraint

Three of those six points are things I would probably have missed if I had
relied on a general checklist. The database constraint, the behaviour when a
booking is refused, and the fact that cancelling has to release the slot are all
specific to this task, and all three are places where the feature could look
finished while being wrong.

The checklists follow two rules. Each line has to be something I can check by
using the application or reading a test result, not something I decide is true.
And where a task has a rule that could be enforced in more than one place, the
checklist says where, so that I cannot tick it off after doing only the easy
half.

### 3.3 How a task moves

This is the sequence the repository shows for every task from T-03 onwards:

1. The requirement in section 1.2 already exists, which is where the task came from.
2. The issue is picked up and its card moves to In Progress.
3. A branch is created, named `feature/<issue number>-<short description>`, for example `feature/12-double-booking`.
4. Work is committed to that branch, and pushing it starts the pipeline.
5. A pull request is opened against `main`, with `Closes #12` in the description so GitHub links them.
6. The card moves to In Review while the pipeline runs.
7. The pipeline has to pass. `main` is protected, so a failing build cannot be merged.
8. The pull request is squash merged, the branch is deleted, the issue closes itself, and the card moves to Done.

Because the branch name contains the issue number and the pull request closes
the issue, the issue, the branch and the pull request are all reachable from one
another in the GitHub interface. Opening any one of them shows the other two.

### 3.4 Current state

Every task is Done except T-21, this section's own issue, which stays In
Progress until the last paragraph is written.

T-01 and T-02 were built before the board existed, as explained at the end of
section 2.7, and their cards carry a comment on each issue recording what was
actually delivered.

The board ended up holding 25 cards rather than the 21 tasks planned in section
1.4. One task and three defects were added while building, each as its own
issue with its own branch and pull request, exactly like a planned task:

| Issue | What it was |
|---|---|
| T-22 (#31) | The home page was a placeholder, so I made it a real landing page |
| #33 | The delivery check collided with my own containers on the shared runner |
| #39 | The CI job timed out saving the Maven cache |
| #42 | The write-up form offered appointments that already had a record |

That is the part of the board I did not plan, and it is the part I would point
at first. #33 and #39 came out of running the pipeline on my own laptop, and
both are written up in section 5.7. #42 came out of the browser tests finding a
real defect in the first week they existed, which is the argument for section 6
made by the tests rather than by me.

Every one of those followed the same route as a feature: issue, branch, pull
request, pipeline, merge. Nothing was fixed directly on `main`.

---

## 4. Continuous integration

### 4.1 Why this project needs it

The obvious answer is that the task asks for it. The more useful answer is that
this particular application has two rules that are easy to break without
noticing, and manual testing would not catch either of them reliably.

The first is the double booking rule. A doctor must never hold two appointments
at the same moment. I enforce it in two places, once in `AppointmentService` so
the receptionist gets a readable message, and once with a unique index in the
database so two simultaneous bookings cannot both succeed. Those two can drift
apart. If I change the service and forget the index, or change the index and
forget the service, the application still starts, still looks right, and still
books appointments. It only fails under a race condition I would never hit by
clicking around. An integration test that runs on every push does catch it.

The second is the access rules. Three roles, each allowed a different part of
the application. Checking that by hand means signing in as three users and
trying every page, which takes a few minutes and which I would stop doing
properly after the third or fourth time. The pipeline does it on every change
and never gets bored.

There is also the database. The schema is built by Flyway migrations, and a
migration that is wrong fails at startup rather than when it is written. Without
a pipeline I would find that out when I next ran the application, which might be
an hour after I made the mistake.

### 4.2 What it does for the workflow

Before the pipeline existed I had to remember to run the tests. That sounds
manageable until you are halfway through something and only meant to change one
line.

Now every push runs the build on its own, and the result is attached to the pull
request as a tick or a cross. I do not decide whether to test. I find out.

The important part is that the check is required. `main` is protected, so a pull
request whose build failed cannot be merged at all, by me or anyone else. That
is the difference between a pipeline that reports and a pipeline that enforces.
A pipeline you can ignore gets ignored the first time you are in a hurry.

Feedback takes about three minutes, which is short enough that I stay on the
same problem while waiting instead of starting something else and losing the
thread.

### 4.3 How it reduces errors

The tests run against a real PostgreSQL 17 database in a container, not an
in-memory substitute. That matters more than it sounds. The unique index that
stops double booking is a partial index, which is a PostgreSQL feature. An
in-memory database would quietly skip it, every test would pass, and the single
most important constraint in the schema would never be exercised.

The pipeline also builds from a clean checkout. If I forget to commit a file,
the build fails even though it works on my machine, because the runner only has
what is actually in the repository.

Every run keeps the test reports, the coverage report and the packaged jar for
thirty days. When something breaks I can compare against the run before it
instead of guessing what changed.

I should be honest about one limitation. My runner is self hosted, and it runs
on the same laptop I write the code on. It uses a clean checkout and installs
its own JDK, so it catches missing files and bad dependencies, but it cannot
prove the application works on a different machine. Nothing in this pipeline
would catch something that only works because of how my Mac is set up. The
container image in section 5 is what closes that gap, because the image carries
its own runtime and runs the same way anywhere.

### 4.4 What it does for collaboration

I am working alone, so I would rather describe what continuous integration gives
a team than pretend I am experiencing it.

It gives everyone the same definition of working. Without it, "it works" means
"it worked on the machine of whoever said that", and the first time two people
disagree there is no way to settle it. With a pipeline, working means the build
is green, and that is the same statement for everybody.

It makes review possible. A reviewer looking at a pull request can see the tests
passed before reading a line, so the review is about whether the change is a
good idea rather than whether it runs.

It stops integration being an event. If everyone merges small changes daily and
the pipeline checks each one, conflicts stay small. Teams that integrate rarely
end up with an integration phase, which is where schedules disappear.

Even alone it is not wasted. My future self in three weeks is effectively
another developer who has forgotten everything. And for this project
specifically, the pipeline is evidence. Anyone marking this can look at the runs
and see which changes passed, instead of taking my word for it.

### 4.5 Versioning strategy

The project uses **semantic versioning**, written `MAJOR.MINOR.PATCH`.

| Part | Goes up when | Example here |
|---|---|---|
| MAJOR | A change breaks something that already worked | Removing the CSV export, or changing a role's permissions so an existing user loses access |
| MINOR | A feature is added and nothing existing breaks | Adding medical records, adding the CSV export |
| PATCH | A defect is fixed and no behaviour is added | Fixing the double booking check so it also catches an edited appointment |

The version lives in one place, the `<version>` element in `pom.xml`. Nothing
else stores it, so there is no chance of two files disagreeing.

**During development** the version is `0.1.0-SNAPSHOT`. The leading zero says
the application is not finished, which under semantic versioning means I am
allowed to change things without calling it a breaking change. The `-SNAPSHOT`
suffix marks a build that is still moving. Two builds of the same snapshot
version are not necessarily the same code, which is exactly why a snapshot
should never be treated as a release.

**At release** I drop the suffix, so `0.1.0-SNAPSHOT` becomes `0.1.0`, and tag
the commit `v0.1.0` in Git. The tag is what makes a version findable later. A
version number with no tag is just a string in a file. The application reaches
`1.0.0` when every requirement in section 1.2 marked Must is built and tested.

**Container images** are tagged three ways, because the three tags answer
different questions:

| Tag | Example | Answers |
|---|---|---|
| Version | `0.1.0` | Which release is this |
| Commit SHA | `cac6d7d` | Exactly which code is in it |
| `latest` | `latest` | What is newest on `main` |

The commit SHA tag is the one that matters when something goes wrong in a
running environment. A version tag can be rebuilt and re-pushed by mistake, but
a SHA points at one commit and cannot drift. If an image is misbehaving I can go
from the running container back to the exact line of code.

Nothing bumps the version automatically. I change it by hand in `pom.xml` when I
release. For a project this size an automated release tool would be more
machinery than the problem deserves, and it would be one more thing to explain
at the defence that is not actually mine.

---

## 5. Continuous delivery

### 5.1 What gets delivered

Continuous integration tells me the code works. It does not put the application
anywhere. Continuous delivery takes the output of a passing build and turns it
into something that can actually be run, then makes it available.

Three things come out of every merge to `main`:

| Artifact | Where it goes | Why it is kept |
|---|---|---|
| Container image | GitHub Container Registry | The application itself, ready to run |
| Test and coverage reports | Workflow artifacts, 30 days | Evidence the build was entitled to publish |
| Build and deployment logs | Workflow artifacts, 30 days | What actually happened, when something did not work |

The jar is also kept, though it matters less now that the image exists. The jar
needs a machine with the right Java version on it. The image does not.

### 5.2 The container image

The image is built in two stages. The first stage has a full JDK and Maven and
builds the jar. The second stage starts from a JRE, copies the jar across, and
throws the build tooling away. The result is 562 MB rather than close to a
gigabyte, and the running image has no compiler in it, which is one less thing
an attacker could use.

Three details in the Dockerfile are deliberate:

**Dependencies are downloaded before the source is copied.** Docker caches each
layer, so when I change a Java file but not `pom.xml`, the rebuild skips the
dependency download entirely. Copying everything at once would re-download the
world on every build.

**The application does not run as root.** The image creates a `hospital` user
and switches to it. If someone found a way to execute code through the
application, they would land as an unprivileged user rather than as root inside
the container.

**The image has a healthcheck.** It asks `/actuator/health/liveness` every
fifteen seconds. This is why that endpoint is public in `SecurityConfig`, since
a healthcheck that gets redirected to a login page would report failure forever.

### 5.3 Tagging

Every image is pushed under three tags.

| Tag | Example | Answers |
|---|---|---|
| Version | `0.1.0-SNAPSHOT` | Which release this is |
| Commit SHA | `sha-56694f2` | Exactly which code is inside |
| `latest` | `latest` | What is newest on `main` |

The SHA tag is the one that matters when something is wrong in a running
environment. `latest` moves, and a version tag can be rebuilt and overwritten by
accident, but a SHA tag points at one commit and always will. Finding out which
code a misbehaving container is running should not involve guesswork.

### 5.4 The pipeline

The delivery workflow runs on a push to `main`, which because of branch
protection only happens through a merged pull request. In order:

1. Check out the source
2. Install JDK 25
3. Run the full build, including the integration tests, and capture the output to `build.log`
4. Read the version from `pom.xml`
5. Sign in to GHCR using the token GitHub issues to the workflow
6. Build the image and push all three tags
7. Pull the image that was just published, start it with Postgres, and wait for the healthcheck
8. Upload the reports, the logs and the jar

Step 3 comes before step 6 on purpose. Nothing is published unless the tests
pass, which is one of the conditions in the task.

Step 7 is the part I would not want to leave out. Publishing an image only
proves it was built. Starting the published image and waiting for it to report
healthy proves it runs. A build can succeed and still produce an image that
dies on startup because of a missing environment variable, and without this step
I would not find out until I tried to demonstrate it.

### 5.5 Deploying to a prototype environment

The task asks for the deployment to be described rather than hosted publicly.
These are the steps, and they are the same ones the pipeline performs in step 7.

**1. Sign in to the registry.** The image is private, so a machine pulling it
needs a GitHub token with `read:packages`:

```
echo $GITHUB_TOKEN | docker login ghcr.io -u babiclara --password-stdin
```

The package is private, so this step is not optional for anyone pulling the
published image, and an anonymous `docker pull` of it returns a 404 rather than
a permission error, which reads like the image does not exist. If you are
reading this without a token, skip steps 1 and 2. The compose file names the
image but also carries `build: .`, so `docker compose up -d` builds it from the
Dockerfile in the repository instead, and everything from step 3 on is the same.
I checked that by cloning the repository into an empty directory and bringing it
up with no registry credentials at all.

**2. Choose the version.** Either the SHA tag for a specific build, or `latest`:

```
export APP_IMAGE=ghcr.io/babiclara/hospital-management-devops:latest
```

**3. Start it.** The compose file brings up PostgreSQL and the application
together. The application waits for the database to report healthy before it
starts, so the order does not have to be managed by hand:

```
docker compose up -d
```

**4. Wait for health.** Flyway runs the migrations on first start, so the first
boot takes longer than later ones:

```
docker compose ps
```

**5. Check it.** The application is on port 8080, and the login page is the
first thing to try. If port 8080 or 5432 is already taken on the machine, both
are configurable, which is how I run it next to another project on my own
laptop:

```
APP_PORT=8081 DB_PORT=5433 docker compose up -d
```

**6. Sign in.** The seed migration creates one account per role so the access
rules can be checked without registering anyone first. They are demo accounts
for this project only, which is why the passwords can sit in a public
repository:

| Username | Password | Role |
| --- | --- | --- |
| `admin` | `admin123` | Administrator |
| `receptionist` | `recep123` | Receptionist |
| `dr.horvat` | `doctor123` | Doctor |
| `dr.kovac` | `doctor123` | Doctor |

Signing in as each one shows FR-25 and FR-26 working: the receptionist has no
Doctors or Users link in the navigation, and going to `/doctors` by hand gives a
403 rather than the page. The administrator has both, and can add an account
from Users that the new person can immediately sign in with.

These four are only the starting point. An administrator adds, edits and
disables accounts from the Users screen, so nobody has to touch the database to
let a new member of staff in. Disabling keeps the record and stops the sign-in,
which is the same shape as deactivating a patient or a doctor. An administrator
cannot disable or demote the account they are signed in with, because locking
yourself out of your own system is not a thing the application should help with.

On a real environment the remaining steps would be a reverse proxy in front for
TLS, the database password supplied as a secret rather than a default, and a
backup of the database volume. None of those are in scope here, but leaving them
unsaid would make the description look more finished than it is.

### 5.6 Recovering from failure

NFR-03 says the application recovers on its own from a container failure. The
compose file sets `restart: unless-stopped` on both services, and I tested what
that actually does rather than assuming.

Running `docker kill` on the container does **not** bring it back. Docker treats
an explicit kill as a deliberate stop by the operator and leaves it stopped. That
surprised me, and it is worth knowing before demonstrating this to anyone.

What the policy does cover is the application exiting on its own. I tested it by
starting the image with an unreachable database address, which makes Spring Boot
fail at startup and the process exit. Docker restarted the container ten times in
ninety seconds before I stopped the test. The policy also brings containers back
when the host or the Docker daemon restarts.

So the honest statement of NFR-03 is: the application recovers automatically
from a crash or a host restart, but not from an operator deliberately stopping
it, which is the correct behaviour.

### 5.7 Known limitations

**The image is built for arm64 only**, because the runner is an Apple Silicon
Mac and it builds natively. Running it on an x86 server would need a
multi-architecture build. That is one flag in the pipeline, but building the
other architecture under emulation makes the build several times slower, and for
a project demonstrated on the machine that builds it the cost is not worth
paying.

**The database password has a default in the compose file.** It is read from
`POSTGRES_PASSWORD` and falls back to `hospital` if nothing is set. That is fine
for a demonstration and would not be acceptable anywhere real.

**The runner shares a machine with me.** This is the part of self-hosting that
cost me a pipeline. Step 7 starts the published image to prove it boots, and the
compose file used to pin the container names to `hospital-app` and
`hospital-db`. The moment I had the application running on my own laptop to look
at something, the delivery run died on `container name "/hospital-db" is already
in use`, which is what happened on the merges of #29 and #30. The build and the
publish had both succeeded, so the image was in the registry, but the step that
proves it starts never got to run.

The fix was to give that step its own compose project and its own container
names:

```
export COMPOSE_PROJECT_NAME=hospital-delivery-check
export APP_CONTAINER=hospital-app-check
export DB_CONTAINER=hospital-db-check
```

The names still default to `hospital-app` and `hospital-db`, so nothing changes
for anyone following the steps above, and the project name keeps the network and
the volume separate as well. I tested it by starting the application on 8081 and
then running the delivery check beside it: both came up, the check verified its
own container on port 18080 and tore down only what it had created.

**The runner's Maven cache stalled the build.** Both workflows used
`actions/setup-java` with `cache: maven`, which saves `~/.m2` to the GitHub
Actions cache when the job ends. On a hosted runner that is worth doing, because
the machine is destroyed afterwards and the next job starts empty. On my laptop
`~/.m2` is simply still there next time, so the cache was being uploaded for no
reason at all, and uploading it took longer than the build. `Post Set up JDK 25`
sat for seventeen minutes and the job hit its thirty minute timeout and was
cancelled, with every real step already green. That was issue #39, and removing
one line fixed it:

| | Before | After |
|---|---|---|
| Typical CI run | 26–30 minutes, sometimes cancelled | under 3 minutes |

**The runner is a process I have to remember to start.** It runs from a terminal
on my laptop, so closing the terminal or letting the machine sleep takes it
offline, and queued jobs sit as Abandoned rather than failing with a message
that says why. I lost time to a run of `TaskAgentSessionExpiredException` that
looked like a network fault and was fixed by restarting `./run.sh`. A hosted
runner is always there; a self-hosted one is only as available as the machine
under it.

A GitHub hosted runner gets a clean machine for every job and this class of
problem cannot happen there. On a self-hosted runner, anything touching ports,
container names or the Docker daemon is shared with whatever else the machine is
doing, and the pipeline has to be written with that in mind.

---

## 6. Choosing a test automation tool

The pipeline already runs unit and integration tests, but nothing yet opens the
application in a browser and uses it the way a receptionist would. For that I
compared Selenium and Playwright.

### 6.1 Selenium

Selenium drives a real browser through WebDriver, which is a W3C standard. It
has been the default choice for browser testing for years, works with every
browser and most languages, and has a Java API that would sit naturally beside
the rest of this project.

What put me off is the waiting. Selenium does not know when the page is ready,
so I have to say so myself with explicit waits. Get that wrong and the test
fails sometimes and passes other times. A test like that is worse than no test,
because my pipeline is a required check and a flaky failure would block a merge
for no real reason.

It also needs a driver that matches the installed browser version. When the
browser updates and the driver does not, the build breaks for a reason that has
nothing to do with my code.

### 6.2 Playwright

Playwright drives the browser through the DevTools protocol instead. It waits
for elements by itself before clicking or typing, so most of the waiting code
disappears and with it most of the flakiness.

`npx playwright install` downloads the browsers it needs, pinned to the version
of Playwright I am using, so there is no driver to keep in step.

It records a trace of a failed test, with a screenshot at every step and the
network traffic. That is something I can upload as a pipeline artifact and
actually look at afterwards, rather than guessing from a stack trace.

### 6.3 Comparison

| | Selenium | Playwright |
|---|---|---|
| Waiting for elements | I write it myself | Built in |
| Browser setup in CI | Driver must match the browser | One install command |
| Speed | Slower | Faster |
| Debugging a failure | Stack trace, screenshot if I add one | Trace with screenshots and network |
| File downloads | Needs browser profile configuration | Part of the API |
| Language for this project | Java, same as the app | TypeScript, a second toolchain |
| Standard | W3C WebDriver | Microsoft's own protocol |
| Age and ecosystem | Much larger | Smaller but growing |

### 6.4 What I chose

I chose **Playwright**.

The deciding one was FR-22, the CSV export. A doctor downloads a file, and the
test has to check what is inside it. In Playwright that is a few lines using the
download API. In Selenium I would have to configure a download directory in the
browser profile, then poll the file system until the file appears, which is
exactly the kind of timing code that works on my machine and fails in the
pipeline.

Flakiness decided the rest. My pipeline is a required status check, so a test
that fails at random does not just annoy me, it stops me merging. Playwright's
automatic waiting removes the most common cause of that.

The trace files matter too. My delivery pipeline already publishes reports and
logs as artifacts, and a Playwright trace fits straight into that. When a test
fails on the runner I can download the trace and see the screen at the moment it
broke.

The cost I am accepting is a second toolchain. The application is Java and
Playwright will run on Node, so the repository will have both, and the pipeline
will need to install Node as well as the JDK. Selenium in Java would have
avoided that. I think it is worth it, because the problems Selenium would bring
are the ones that waste time on every run, and one extra install step is paid
once in the workflow file.
### 6.5 The browser tests

They live in `e2e/` and run with Playwright against a running application.
Three tests, one per requirement they cover:

| Test | Covers |
| --- | --- |
| A receptionist signs in and books a visit | FR-13 |
| The same doctor cannot be booked twice in one slot | FR-14 |
| A doctor writes up a visit and exports the CSV | FR-22 |

The export test writes a note containing a comma and a quotation mark, then
asserts the downloaded file escapes both, which is the part a unit test on the
service cannot prove end to end.

To run them against a local stack:

```
APP_PORT=8081 DB_PORT=5433 docker compose up -d
cd e2e && npm ci && npx playwright install chromium
E2E_BASE_URL=http://localhost:8081 npx playwright test
```

In the pipeline they are a separate `e2e` job in the delivery workflow. It runs
after the image is pushed and pulls that exact image back down by its
`sha-` tag, so the tests exercise the artifact that was published rather than a
fresh local build. The HTML report, any failure screenshots, videos and traces,
and the application log are uploaded as an artifact on every run. A failing
browser test fails the job, and so fails the workflow.

They run one at a time, not in parallel. All three share one application and
one database, and appointments are the thing they create, so parallel workers
would compete for the same slots. Each run also picks a slot of its own, so
re-running the suite never clashes with what an earlier run left behind. My
first attempt derived that slot from the clock, which was not enough: two runs
in the same minute asked for the same slot and the second one failed against
the bookings the first had left.


## 7. Monitoring

### 7.1 What I needed to watch

Three things, taken from the non-functional requirements rather than invented
for the sake of having graphs:

- **NFR-01**, that a normal request finishes within two seconds. An average
  hides this, so I needed the distribution and the share of requests inside the
  target.
- **NFR-02 and NFR-03**, that the application stays up and comes back by itself
  when it falls over. That needs something watching from outside the container.
- Something specific to this application. Request counts are the same for every
  web application; appointments booked and refused are not.

### 7.2 The tools I considered

**Prometheus and Grafana.** Prometheus pulls metrics from an HTTP endpoint on a
timer and stores them as time series. Grafana draws them. Spring Boot already
speaks this through Micrometer, so the application side is an endpoint and a
dependency.

**The Elastic stack.** Elasticsearch, Logstash and Kibana, with Metricbeat for
metrics. It is strongest on logs: full text search over everything the
application wrote, which Prometheus cannot do at all.

**A hosted service.** Datadog, New Relic or Grafana Cloud. No infrastructure to
run, alerting and dashboards included, and agents that understand Spring Boot
out of the box.

### 7.3 Comparison

| | Prometheus + Grafana | Elastic stack | Hosted service |
| --- | --- | --- | --- |
| Fits Micrometer | Native, one dependency | Needs Metricbeat or a shipper | Native, via an agent |
| Runs in my compose file | Two containers | Three or four, and heavy | Nothing to run |
| Memory on my laptop | Modest | Elasticsearch alone wants gigabytes | None |
| Good at metrics | Yes | Adequate | Yes |
| Good at logs | No | Yes, far better | Yes |
| Cost | None | None | Free tier, then paid |
| Works offline | Yes | Yes | No, needs an account and the internet |
| Reproducible for a marker | Config files in the repository | Config files in the repository | They would need their own account |

### 7.4 What I chose

**Prometheus and Grafana.**

The deciding one was reproducibility. Everything else in this project runs from
`docker compose up` with the configuration in the repository, and a hosted
service would have broken that: anyone wanting to see the dashboard would need
an account and an API key I cannot commit. Two more containers keeps the whole
project in one command.

Elastic lost on weight rather than on quality. My runner, my database, my
application and the browser tests already share one laptop, and Elasticsearch
would have been the largest thing on it by some margin. The problem I set out to
solve is metrics, not log search. If I needed to search logs this would be the
other way round, and `docker compose logs` is enough at this size.

What I am accepting is that Prometheus cannot answer questions about individual
requests. It can tell me the 99th percentile got worse; it cannot tell me which
request was slow. For that I would add tracing, which is out of scope here.

### 7.5 The dashboard

Start it with the monitoring profile. The application and the database still
come up on their own without it, which is what the pipeline and the browser
tests use:

```
APP_PORT=8081 DB_PORT=5433 docker compose --profile monitoring up -d
```

Grafana is on `http://localhost:3000` and the dashboard is provisioned, so there
is nothing to import. Viewing is anonymous; signing in as `admin` / `admin` is
only needed to change something. Prometheus is on `http://localhost:9090` and
scrapes `/actuator/prometheus` every five seconds.

Seven panels, each tied to something I said I would check:

| Panel | Why it is there |
| --- | --- |
| Application up | NFR-02 and NFR-03. Goes red the moment a scrape fails |
| Requests finishing inside 2 s | NFR-01, straight from the 2 s histogram bucket |
| Error rate | Share of requests answered 4xx or 5xx |
| Appointments booked | The application's own counter |
| Request rate by outcome | Throughput, split by how requests ended |
| Request duration | Median, 95th and 99th percentile, with the 2 s target marked |
| Appointment outcomes | Booked, refused as a clash, and cancelled |

The refusals panel is the one I find most useful. A spike there is the double
booking rule firing, which is a business event rather than a technical one, and
no generic monitoring agent would have known to show it.

### 7.6 Proving the application recovers

This is NFR-03, and getting it right took two attempts.

My first plan was the obvious one, `docker kill hospital-app`, and the container
never came back. Five minutes later it was still exited with `RestartCount=0`.
I checked it on a throwaway container to be sure it was not something about my
application:

```
docker run -d --restart unless-stopped --name t alpine sleep 3600
docker kill t          # exits, and stays exited
```

Docker records an explicit kill as a manual stop, and `unless-stopped` means
exactly that: it will not restart something a person stopped on purpose. The
restart policy was never broken. My test was wrong, and the README said to run
that test, which would have made the policy look broken to anyone who tried it.

What actually demonstrates it is the application process dying on its own:

```
docker exec hospital-app kill -15 1
```

Signal 15 reaches the JVM, which shuts down, so the container exits by itself
and the policy applies. Sending signal 9 instead does nothing at all, because
the kernel will not deliver an unhandled signal to PID 1 from inside its own
namespace.

The dashboard showed it:

```
before      up=1  running/healthy/restarts=0
  +5s       up=0  <- dashboard shows it down   running/starting/restarts=1
  +10s      up=1  <- back on its own           running/healthy/restarts=1
```

Down and back inside ten seconds, without me doing anything, and visible on the
dashboard rather than taken on trust.

---

## 8. Where the project ended up

Twenty-two tasks, three defects, twenty-one merged pull requests. The pull
requests are numbered from 22 because the first twenty-one numbers in the
repository are the planned task issues themselves.

Every change in this repository went the same way round: an issue first, then a
branch named after it, then a pull request that closes it, then a pipeline that
had to pass before `main` would take it. `main` is protected, so that is not a
convention I kept to out of discipline, it is the only route in. The three
defects took that route too.

What runs without me on a merge to `main`:

| | |
|---|---|
| 84 JUnit tests | 16 classes, integration tests on a real PostgreSQL through Testcontainers |
| 3 Playwright tests | against the published image, not a local build |
| An image on GHCR | tagged with the version, the commit SHA and `latest` |
| A start-up check | the published image is pulled, started and waited on until healthy |
| A dashboard | seven panels on Prometheus data, provisioned from files in the repository |

The parts I would fix first are in section 5.7, and they are all consequences of
one decision: the runner is my own laptop. That decision is also what made the
project worth writing up, because a hosted runner would have hidden every
problem in it.

The application is still a small administrative web application, and that was
always the point. What is around it is the work.
