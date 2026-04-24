export function parseDmyDate(value) {
  if (typeof value !== 'string') {
    return null;
  }

  const trimmed = value.trim();
  const match = trimmed.match(/^(\d{2})\/(\d{2})\/(\d{4})$/);
  if (!match) {
    return null;
  }

  const day = Number(match[1]);
  const month = Number(match[2]);
  const year = Number(match[3]);
  const parsed = new Date(year, month - 1, day);

  if (
    parsed.getFullYear() !== year
    || parsed.getMonth() !== month - 1
    || parsed.getDate() !== day
  ) {
    return null;
  }

  return parsed;
}

export function toDateStamp(value) {
  const parsed = parseDmyDate(value);
  return parsed ? parsed.getTime() : null;
}

export function filterProjectsByDateRange(projects, dateFrom, dateTo) {
  const fromStamp = toDateStamp(dateFrom);
  const toStamp = toDateStamp(dateTo);

  if (fromStamp == null && toStamp == null) {
    return projects;
  }

  return projects.filter((project) => {
    const startStamp = toDateStamp(project.start_date);
    const endStamp = toDateStamp(project.end_date);

    if (fromStamp != null && (startStamp == null || startStamp < fromStamp)) {
      return false;
    }

    if (toStamp != null && (endStamp == null || endStamp > toStamp)) {
      return false;
    }

    return true;
  });
}
