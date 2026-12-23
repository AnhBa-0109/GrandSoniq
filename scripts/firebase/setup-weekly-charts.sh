#!/usr/bin/env bash
# Run once from Google Cloud Shell as an administrator of grandsoniq.
set -euo pipefail

project=grandsoniq
number=110747047966
sa="github-weekly-charts@$project.iam.gserviceaccount.com"
pool=github-grandsoniq
provider=github-actions
repo_id=1471707340
owner_id=174188046
workflow='hgun-nugye/GrandSoniq/.github/workflows/weekly-charts.yml@refs/heads/master'
role=weeklyChartPublisher
permissions='datastore.entities.get,datastore.entities.list,datastore.entities.create,datastore.entities.update'
condition="assertion.repository_id=='$repo_id' && assertion.repository_owner_id=='$owner_id' && assertion.ref=='refs/heads/master' && assertion.workflow_ref=='$workflow' && (assertion.event_name=='schedule' || assertion.event_name=='workflow_dispatch')"
mapping='google.subject=assertion.sub,attribute.repository_id=assertion.repository_id'
issuer='https://token.actions.githubusercontent.com'
pool_args=(--project="$project" --location=global)
provider_args=("${pool_args[@]}" --workload-identity-pool="$pool")

[[ "$(gcloud projects describe "$project" --format='value(projectNumber)')" == "$number" ]] || {
  echo 'Unexpected project number or insufficient access.' >&2
  exit 1
}

gcloud services enable iam.googleapis.com iamcredentials.googleapis.com \
  sts.googleapis.com firestore.googleapis.com --project="$project"

if ! gcloud iam service-accounts describe "$sa" --project="$project" >/dev/null 2>&1; then
  gcloud iam service-accounts create github-weekly-charts \
    --display-name='GrandSoniq Weekly Charts' --project="$project"
fi

if ! gcloud iam roles describe "$role" --project="$project" >/dev/null 2>&1; then
  gcloud iam roles create "$role" --project="$project" --title='GrandSoniq Weekly Chart Publisher' \
    --permissions="$permissions" --stage=GA
fi
gcloud iam roles describe "$role" --project="$project" --format=json |
  jq -e --arg wanted "$permissions" '(.includedPermissions | sort) == ($wanted | split(",") | sort)' >/dev/null ||
  { echo 'Existing role permissions differ. Review before granting.' >&2; exit 1; }

if ! gcloud iam workload-identity-pools describe "$pool" "${pool_args[@]}" >/dev/null 2>&1; then
  gcloud iam workload-identity-pools create "$pool" "${pool_args[@]}" --display-name='GrandSoniq GitHub Actions'
fi
if ! gcloud iam workload-identity-pools providers describe "$provider" "${provider_args[@]}" >/dev/null 2>&1; then
  gcloud iam workload-identity-pools providers create-oidc "$provider" "${provider_args[@]}" \
    --issuer-uri="$issuer" --attribute-mapping="$mapping" --attribute-condition="$condition"
fi
# A principalSet is scoped to a pool. Do not share this pool with other providers.
gcloud iam workload-identity-pools providers list "${provider_args[@]}" --format=json |
  jq -e --arg name "/providers/$provider" --arg issuer "$issuer" --arg condition "$condition" '
    length == 1 and (.[0] |
      (.name | endswith($name)) and .oidc.issuerUri == $issuer and
      .attributeMapping["attribute.repository_id"] == "assertion.repository_id" and
      .attributeCondition == $condition and .disabled != true)' >/dev/null ||
  { echo 'Review the existing pool and provider before binding.' >&2; exit 1; }

gcloud projects add-iam-policy-binding "$project" --member="serviceAccount:$sa" \
  --role="projects/$project/roles/$role" --condition=None --format=none
gcloud iam service-accounts add-iam-policy-binding "$sa" --project="$project" \
  --role=roles/iam.workloadIdentityUser \
  --member="principalSet://iam.googleapis.com/projects/$number/locations/global/workloadIdentityPools/$pool/attribute.repository_id/$repo_id" \
  --condition=None --format=none

echo 'GrandSoniq: IAM ready. Run the Weekly Charts workflow on upstream master after merge.'
