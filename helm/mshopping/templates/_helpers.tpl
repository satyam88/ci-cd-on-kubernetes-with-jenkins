{{/* Resource name prefix, e.g. dev-mshopping */}}
{{- define "mshopping.fullname" -}}
{{- printf "%s-%s" (required "environment is required: use -f values-<env>.yaml" .Values.environment) .Chart.Name -}}
{{- end -}}

{{/* Selector labels. Immutable on a Deployment, so do not change them. */}}
{{- define "mshopping.selectorLabels" -}}
app: {{ .Chart.Name }}
env: {{ include "mshopping.fullname" . }}
{{- end -}}

{{/* Labels for every resource */}}
{{- define "mshopping.labels" -}}
{{ include "mshopping.selectorLabels" . }}
layer: frontend
{{- end -}}
